package mega.privacy.android.feature.zipbrowser.presentation.browser.view

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The item count of the current folder, shown below the app bar.
 */
@Composable
internal fun ZipEntryCountHeader(count: Int, modifier: Modifier = Modifier) {
    MegaText(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        text = pluralStringResource(sharedR.plurals.general_num_items_template, count, count),
        textColor = TextColor.Secondary,
        style = AppTheme.typography.bodyMedium,
    )
}

@Composable
internal fun ZipBrowserEmptyView(modifier: Modifier = Modifier) {
    EmptyStateView(
        modifier = modifier,
        imagePainter = painterResource(id = iconPackR.drawable.ic_empty_folder),
        title = stringResource(sharedR.string.context_empty_folder_title),
    )
}

/**
 * Names what actually went wrong rather than blaming the archive format, which is what the previous
 * browser did for every failure including an encrypted archive. Only a lost connection is offered a
 * retry: a damaged archive reads the same way every time.
 *
 * The causes are listed without an else branch, so that a new [ZipArchiveException] does not
 * compile until it has a message. A password is asked for in a dialog and an entry failure is shown
 * for that entry, so those causes only reach this view by mistake and get the damaged message.
 *
 * @param archiveName the archive the user opened, named when it is the archive itself that is damaged
 */
@Composable
internal fun ZipBrowserErrorView(
    cause: ZipArchiveException,
    archiveName: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (title, description) = when (cause) {
        is ZipArchiveException.UnsupportedFormat ->
            stringResource(sharedR.string.zip_browser_error_unsupported_format_title) to
                    stringResource(sharedR.string.zip_browser_error_unsupported_format_description)

        is ZipArchiveException.InsufficientStorage ->
            stringResource(sharedR.string.zip_browser_error_insufficient_storage_title) to
                    stringResource(sharedR.string.zip_browser_error_insufficient_storage_description)

        is ZipArchiveException.RemoteReadFailed ->
            stringResource(sharedR.string.zip_browser_error_offline_title) to
                    stringResource(sharedR.string.zip_browser_error_offline_description)

        is ZipArchiveException.Corrupted,
        is ZipArchiveException.EntryNameUndecodable,
        is ZipArchiveException.EntryExtractionFailed,
        is ZipArchiveException.UnsafeEntryPath,
        is ZipArchiveException.EntryCopyFailed,
        ZipArchiveException.PasswordRequired,
        ZipArchiveException.WrongPassword,
            ->
            stringResource(sharedR.string.zip_browser_error_damaged_title) to
                    stringResource(sharedR.string.zip_browser_error_damaged_description, archiveName)
    }

    EmptyStateView(
        modifier = modifier,
        imagePainter = painterResource(id = iconPackR.drawable.ic_empty_folder),
        title = title,
        description = SpannableText(description),
        primaryAction = if (cause is ZipArchiveException.RemoteReadFailed) {
            @Composable {
                PrimaryFilledButton(
                    modifier = Modifier
                        .wrapContentSize()
                        .testTag(ZIP_BROWSER_ERROR_RETRY_TAG),
                    text = stringResource(sharedR.string.general_try_again),
                    onClick = onRetry,
                )
            }
        } else {
            null
        },
    )
}

/**
 * Shown instead of extracting an entry that would not fit, naming the file and how much space to
 * free so the user knows what it takes to open it.
 */
@Composable
internal fun ZipNotEnoughSpaceDialog(
    fileName: String,
    bytesToFree: Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicDialog(
        modifier = modifier.testTag(ZIP_BROWSER_NOT_ENOUGH_SPACE_DIALOG_TAG),
        title = stringResource(sharedR.string.zip_browser_not_enough_space_title),
        description = stringResource(
            sharedR.string.zip_browser_not_enough_space_message,
            formatFileSize(bytesToFree, LocalContext.current),
            fileName,
        ),
        positiveButtonText = stringResource(sharedR.string.general_ok_only),
        onPositiveButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

internal const val ZIP_BROWSER_ERROR_RETRY_TAG = "zip_browser_state_views:error_retry"
internal const val ZIP_BROWSER_NOT_ENOUGH_SPACE_DIALOG_TAG =
    "zip_browser_state_views:not_enough_space_dialog"
