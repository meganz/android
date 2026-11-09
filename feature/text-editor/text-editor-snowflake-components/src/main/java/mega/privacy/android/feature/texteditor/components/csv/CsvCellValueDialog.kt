package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Shows the full value of a grid cell, which the grid itself cuts to one line, with a Copy
 * action. A value longer than [DialogValueMaxChars] characters is cut in the dialog as well,
 * because the dialog does not scroll.
 *
 * @param onCopy copies the whole value; the dialog is dismissed first
 */
@Composable
fun CsvCellValueDialog(
    title: String,
    value: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownValue = if (value.length > DialogValueMaxChars) {
        value.take(DialogValueMaxChars) + Ellipsis
    } else {
        value
    }
    BasicDialog(
        title = title,
        description = shownValue,
        positiveButtonText = stringResource(sharedR.string.general_copy),
        onPositiveButtonClicked = {
            onDismiss()
            onCopy()
        },
        negativeButtonText = stringResource(sharedR.string.general_close),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
        modifier = modifier.testTag(CSV_CELL_VALUE_DIALOG_TAG),
    )
}

private const val DialogValueMaxChars = 2_000
private const val Ellipsis = "…"
const val CSV_CELL_VALUE_DIALOG_TAG = "csv_cell_value_dialog"