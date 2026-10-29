package mega.privacy.android.core.nodecomponents.sheet.upload

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagGate
import mega.privacy.android.navigation.contract.featureflag.FeatureFlagResolver
import mega.privacy.android.navigation.contract.featureflag.LocalFeatureFlagResolver
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.CloudDriveCaptureMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveImportFromAnotherCloudMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveNewFolderMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveNewTextFileMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveScanDocumentMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveUploadFilesMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveUploadFolderMenuToolbarEvent
import mega.privacy.mobile.analytics.event.OpenLinkMenuItemEvent

/**
 * Material 3 bottom sheet for home FAB options.
 *
 * @param onImportFromAnotherCloudClicked Opens the migration tool. When it is null, the sheet does
 * not show the "Import from another cloud" item, because only the Cloud Drive supports it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadOptionsBottomSheet(
    onUploadFilesClicked: () -> Unit,
    onUploadFolderClicked: () -> Unit,
    onScanDocumentClicked: () -> Unit,
    onCaptureClicked: () -> Unit,
    onNewFolderClicked: () -> Unit,
    onNewTextFileClicked: () -> Unit,
    onOpenLinkClicked: () -> Unit,
    onDismissSheet: () -> Unit,
    modifier: Modifier = Modifier,
    onImportFromAnotherCloudClicked: (() -> Unit)? = null,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
    MegaModalBottomSheet(
        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
        onDismissRequest = onDismissSheet,
        modifier = modifier
            .statusBarsPadding()
            .semantics { testTagsAsResourceId = true }
            .testTag(TEST_TAG_UPLOAD_OPTIONS_SHEET),
        sheetState = sheetState,
        windowInsets = WindowInsets.navigationBars
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .verticalScroll(rememberScrollState())
        ) {
            UploadOptionItem(
                text = stringResource(id = sharedR.string.upload_bottom_sheet_action_upload_files),
                icon = IconPack.Medium.Thin.Outline.FileUpload,
                testTag = TEST_TAG_UPLOAD_FILES_ACTION,
                onClick = {
                    Analytics.tracker.trackEvent(CloudDriveUploadFilesMenuToolbarEvent)
                    onUploadFilesClicked()
                    onDismissSheet()
                },
            )
            UploadOptionItem(
                text = stringResource(id = sharedR.string.upload_bottom_sheet_action_upload_folder),
                icon = IconPack.Medium.Thin.Outline.FolderArrow,
                testTag = TEST_TAG_UPLOAD_FOLDER_ACTION,
                onClick = {
                    Analytics.tracker.trackEvent(CloudDriveUploadFolderMenuToolbarEvent)
                    onUploadFolderClicked()
                    onDismissSheet()
                },
            )
            if (onImportFromAnotherCloudClicked != null) {
                FeatureFlagGate(feature = ApiFeatures.MigrationTool) {
                    UploadOptionItem(
                        text = stringResource(id = sharedR.string.upload_bottom_sheet_action_import_from_another_cloud),
                        icon = IconPack.Medium.Thin.Outline.Cloud,
                        testTag = TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION,
                        onClick = {
                            Analytics.tracker.trackEvent(CloudDriveImportFromAnotherCloudMenuToolbarEvent)
                            onImportFromAnotherCloudClicked()
                            onDismissSheet()
                        },
                    )
                }
            }
            UploadOptionItem(
                text = stringResource(id = sharedR.string.upload_bottom_sheet_action_menu_scan_document),
                icon = IconPack.Medium.Thin.Outline.FileScan,
                testTag = TEST_TAG_SCAN_DOCUMENT_ACTION,
                onClick = {
                    Analytics.tracker.trackEvent(CloudDriveScanDocumentMenuToolbarEvent)
                    onScanDocumentClicked()
                    onDismissSheet()
                },
            )
            UploadOptionItem(
                text = stringResource(id = sharedR.string.upload_bottom_sheet_action_menu_take_picture),
                icon = IconPack.Medium.Thin.Outline.Camera,
                testTag = TEST_TAG_CAPTURE_ACTION,
                onClick = {
                    Analytics.tracker.trackEvent(CloudDriveCaptureMenuToolbarEvent)
                    onCaptureClicked()
                    onDismissSheet()
                },
            )
            UploadOptionItem(
                text = stringResource(id = sharedR.string.general_new_folder),
                icon = IconPack.Medium.Thin.Outline.FolderPlus01,
                testTag = TEST_TAG_NEW_FOLDER_ACTION,
                onClick = {
                    Analytics.tracker.trackEvent(CloudDriveNewFolderMenuToolbarEvent)
                    onNewFolderClicked()
                    onDismissSheet()
                },
            )
            UploadOptionItem(
                text = stringResource(id = sharedR.string.general_new_text_file),
                icon = IconPack.Medium.Thin.Outline.FilePlus02,
                testTag = TEST_TAG_NEW_TEXT_FILE_ACTION,
                onClick = {
                    Analytics.tracker.trackEvent(CloudDriveNewTextFileMenuToolbarEvent)
                    onNewTextFileClicked()
                    onDismissSheet()
                },
            )
            UploadOptionItem(
                text = stringResource(id = sharedR.string.open_link_dialog_title),
                icon = IconPack.Medium.Thin.Outline.Link01,
                testTag = TEST_TAG_OPEN_LINK_ACTION,
                onClick = {
                    Analytics.tracker.trackEvent(OpenLinkMenuItemEvent)
                    onOpenLinkClicked()
                    onDismissSheet()
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@CombinedThemePreviews
@Composable
private fun CreateNewNodeBottomSheetPreview() {
    CompositionLocalProvider(LocalFeatureFlagResolver provides FeatureFlagResolver { true }) {
        AndroidThemeForPreviews {
            UploadOptionsBottomSheet(
                onUploadFilesClicked = {},
                onUploadFolderClicked = {},
                onScanDocumentClicked = {},
                onCaptureClicked = {},
                onNewFolderClicked = {},
                onNewTextFileClicked = {},
                onOpenLinkClicked = {},
                onDismissSheet = {},
                onImportFromAnotherCloudClicked = {},
            )
        }
    }
}

internal const val TEST_TAG_UPLOAD_OPTIONS_SHEET = "home_fab_options_panel"
internal const val TEST_TAG_UPLOAD_FILES_ACTION =
    "$TEST_TAG_UPLOAD_OPTIONS_SHEET:upload_files_action"
internal const val TEST_TAG_UPLOAD_FOLDER_ACTION =
    "$TEST_TAG_UPLOAD_OPTIONS_SHEET:upload_folder_action"
internal const val TEST_TAG_IMPORT_FROM_ANOTHER_CLOUD_ACTION =
    "$TEST_TAG_UPLOAD_OPTIONS_SHEET:import_from_another_cloud_action"
internal const val TEST_TAG_SCAN_DOCUMENT_ACTION =
    "$TEST_TAG_UPLOAD_OPTIONS_SHEET:scan_document_action"
internal const val TEST_TAG_CAPTURE_ACTION = "$TEST_TAG_UPLOAD_OPTIONS_SHEET:capture_action"
internal const val TEST_TAG_NEW_FOLDER_ACTION = "$TEST_TAG_UPLOAD_OPTIONS_SHEET:new_folder_action"
internal const val TEST_TAG_NEW_TEXT_FILE_ACTION =
    "$TEST_TAG_UPLOAD_OPTIONS_SHEET:new_text_file_action"
internal const val TEST_TAG_OPEN_LINK_ACTION =
    "$TEST_TAG_UPLOAD_OPTIONS_SHEET:open_link_action"