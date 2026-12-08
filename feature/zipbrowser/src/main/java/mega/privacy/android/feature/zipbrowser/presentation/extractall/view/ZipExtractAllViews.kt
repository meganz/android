package mega.privacy.android.feature.zipbrowser.presentation.extractall.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import mega.android.core.ui.components.dialogs.BasicDialog
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.list.OneLineListItem
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.privacy.android.core.formatter.formatFileSize
import mega.privacy.android.feature.zipbrowser.model.ZipExtractAllInfo
import mega.privacy.android.feature.zipbrowser.presentation.extractall.ZipExtractAllMessages
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllOutcome
import mega.privacy.android.feature.zipbrowser.presentation.extractall.model.ZipExtractAllResult
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

/**
 * The two places a whole archive can be extracted to, under the archive's name, file count and
 * size.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ZipExtractAllSheet(
    info: ZipExtractAllInfo,
    onExtractToDevice: () -> Unit,
    onExtractToCloudDrive: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val dismissThen: (() -> Unit) -> Unit = { action ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }
    MegaModalBottomSheet(
        modifier = modifier.testTag(ZIP_EXTRACT_ALL_SHEET_TAG),
        sheetState = sheetState,
        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
        onDismissRequest = onDismiss,
    ) {
        ZipExtractAllSheetContent(
            info = info,
            onExtractToDevice = { dismissThen(onExtractToDevice) },
            onExtractToCloudDrive = { dismissThen(onExtractToCloudDrive) },
        )
    }
}

/**
 * The body of [ZipExtractAllSheet]. It is separate from the sheet because a modal bottom sheet
 * draws in its own window, which a screenshot test cannot capture.
 */
@Composable
internal fun ZipExtractAllSheetContent(
    info: ZipExtractAllInfo,
    onExtractToDevice: () -> Unit,
    onExtractToCloudDrive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        FlexibleLineListItem(
            title = info.archiveName,
            subtitle = pluralStringResource(
                sharedR.plurals.zip_browser_extract_all_sheet_subtitle,
                info.fileCount,
                info.fileCount,
                formatFileSize(info.totalBytes, LocalContext.current),
            ),
            leadingElement = {
                Image(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(32.dp),
                    painter = painterResource(iconPackR.drawable.ic_compressed_medium_solid),
                    contentDescription = null,
                )
            },
        )
        ExtractAllOption(
            text = stringResource(sharedR.string.zip_browser_extract_all_to_device),
            testTag = ZIP_EXTRACT_ALL_TO_DEVICE_TAG,
            isCloudDrive = false,
            onClick = onExtractToDevice,
        )
        ExtractAllOption(
            text = stringResource(sharedR.string.zip_browser_extract_all_to_cloud_drive),
            testTag = ZIP_EXTRACT_ALL_TO_CLOUD_DRIVE_TAG,
            isCloudDrive = true,
            onClick = onExtractToCloudDrive,
        )
    }
}

@Composable
private fun ExtractAllOption(
    text: String,
    testTag: String,
    isCloudDrive: Boolean,
    onClick: () -> Unit,
) {
    OneLineListItem(
        modifier = Modifier.testTag(testTag),
        text = text,
        leadingElement = {
            MegaIcon(
                modifier = Modifier.align(Alignment.Center),
                painter = rememberVectorPainter(
                    if (isCloudDrive) {
                        IconPack.Medium.Thin.Outline.CloudUpload
                    } else {
                        IconPack.Medium.Thin.Outline.Download
                    }
                ),
                contentDescription = null,
                tint = IconColor.Primary,
            )
        },
        onClickListener = onClick,
    )
}

/**
 * The result of an Extract all that did not extract every file: the number of extracted files,
 * the files that failed and the reason.
 */
@Composable
internal fun ZipExtractAllFailuresDialog(
    result: ZipExtractAllResult,
    outcome: ZipExtractAllOutcome.Finished,
    onViewFiles: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    BasicDialog(
        modifier = modifier.testTag(ZIP_EXTRACT_ALL_FAILURES_DIALOG_TAG),
        title = ZipExtractAllMessages.failedTitle(resources, outcome),
        description = ZipExtractAllMessages.failedBody(
            resources,
            result.request.destination,
            outcome,
        ),
        positiveButtonText = stringResource(sharedR.string.zip_browser_extract_all_view_files),
        onPositiveButtonClicked = {
            onDismiss()
            onViewFiles()
        },
        negativeButtonText = stringResource(sharedR.string.general_ok_only),
        onNegativeButtonClicked = onDismiss,
        onDismiss = onDismiss,
    )
}

@CombinedThemePreviews
@Composable
private fun ZipExtractAllSheetContentPreview() {
    AndroidThemeForPreviews {
        ZipExtractAllSheetContent(
            info = ZipExtractAllInfo(
                archiveName = "Summer Trip.zip",
                fileCount = 24,
                totalBytes = 13_000_000L,
            ),
            onExtractToDevice = {},
            onExtractToCloudDrive = {},
        )
    }
}

internal const val ZIP_EXTRACT_ALL_SHEET_TAG = "zip_extract_all:sheet"
internal const val ZIP_EXTRACT_ALL_TO_DEVICE_TAG = "zip_extract_all:to_device"
internal const val ZIP_EXTRACT_ALL_TO_CLOUD_DRIVE_TAG = "zip_extract_all:to_cloud_drive"
internal const val ZIP_EXTRACT_ALL_FAILURES_DIALOG_TAG = "zip_extract_all:failures_dialog"
