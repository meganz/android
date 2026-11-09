package mega.privacy.android.feature.texteditor.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import mega.android.core.ui.components.banner.TopWarningBanner
import mega.privacy.android.feature.texteditor.components.csv.CsvDiagnostic

/** Names the first problem the CSV parser recovered from, above the table. */
@Composable
internal fun CsvDiagnosticsBanner(
    diagnostic: CsvDiagnostic,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopWarningBanner(
        body = when (diagnostic) {
            is CsvDiagnostic.InconsistentColumns -> CsvInconsistentColumnsWarning
            is CsvDiagnostic.UnclosedQuote, is CsvDiagnostic.RunawayQuote ->
                CsvUnclosedQuoteWarningTemplate.format(diagnostic.line + 1)
        },
        showCancelButton = true,
        onCancelButtonClick = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TEXT_EDITOR_CSV_DIAGNOSTICS_BANNER_TAG),
    )
}

/** Tells the user that the CSV file opens as plain text because it has more columns than the table can show. */
@Composable
internal fun CsvTooManyColumnsBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopWarningBanner(
        body = CsvTooManyColumnsWarning,
        showCancelButton = true,
        onCancelButtonClick = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TEXT_EDITOR_CSV_TOO_MANY_COLUMNS_BANNER_TAG),
    )
}

/** Tells the user that Edit mode shows the CSV file as plain text because the table is too large to edit. */
@Composable
internal fun CsvTooLargeToEditBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopWarningBanner(
        body = CsvTooLargeToEditWarning,
        showCancelButton = true,
        onCancelButtonClick = onDismiss,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TEXT_EDITOR_CSV_TOO_LARGE_TO_EDIT_BANNER_TAG),
    )
}

internal const val TEXT_EDITOR_CSV_DIAGNOSTICS_BANNER_TAG = "text_editor:csv_diagnostics_banner"
internal const val TEXT_EDITOR_CSV_TOO_MANY_COLUMNS_BANNER_TAG = "text_editor:csv_too_many_columns_banner"
internal const val TEXT_EDITOR_CSV_TOO_LARGE_TO_EDIT_BANNER_TAG = "text_editor:csv_too_large_to_edit_banner"

// TODO Move the CSV table strings to strings_shared.xml and Weblate once the product team confirms the wording.
private const val CsvInconsistentColumnsWarning = "Some rows have a different number of columns."
private const val CsvUnclosedQuoteWarningTemplate = "A quote opened on line %1\$d is not closed."
private const val CsvTooManyColumnsWarning =
    "This file has too many columns to show as a table. It opens as plain text."
private const val CsvTooLargeToEditWarning =
    "This file is too large to edit as a table. It is edited as plain text."
