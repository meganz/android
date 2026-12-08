package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mega.android.core.ui.components.divider.SubtleDivider
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.list.FlexibleLineListItem
import mega.android.core.ui.components.sheets.MegaModalBottomSheet
import mega.android.core.ui.components.sheets.MegaModalBottomSheetBackground
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Bottom sheet with the options to change the profile picture.
 *
 * The sheet closes before it invokes the callback of the selected option.
 *
 * @param canChooseFromCloudDrive true to show the option to choose a picture from the Cloud Drive
 * @param canDeletePicture true to show the option to delete the current profile picture
 * @param onDismiss invoked each time the sheet closes. If the user selects an option, it is
 * invoked before the callback of that option.
 * @param onTakePictureClick
 * @param onChoosePictureClick
 * @param onChooseFromCloudDriveClick
 * @param onDeletePictureClick
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditProfilePictureBottomSheet(
    canChooseFromCloudDrive: Boolean,
    canDeletePicture: Boolean,
    onDismiss: () -> Unit,
    onTakePictureClick: () -> Unit,
    onChoosePictureClick: () -> Unit,
    onChooseFromCloudDriveClick: () -> Unit,
    onDeletePictureClick: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val coroutineScope = rememberCoroutineScope()

    var isClosing by remember { mutableStateOf(false) }

    // The action runs from invokeOnCompletion so that it also runs when a touch on the sheet
    // interrupts the hide animation. isClosing makes sure that only the first selected option
    // runs, and the isActive check skips the action when the sheet left the composition.
    val close = { action: () -> Unit ->
        if (!isClosing) {
            isClosing = true
            coroutineScope
                .launch { sheetState.hide() }
                .invokeOnCompletion {
                    if (coroutineScope.isActive) {
                        onDismiss()
                        action()
                    }
                }
        }
    }

    MegaModalBottomSheet(
        modifier = Modifier.testTag(EDIT_PROFILE_PICTURE_SHEET_TAG),
        bottomSheetBackground = MegaModalBottomSheetBackground.Surface1,
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        EditProfilePictureSheetContent(
            canChooseFromCloudDrive = canChooseFromCloudDrive,
            canDeletePicture = canDeletePicture,
            onTakePictureClick = { close(onTakePictureClick) },
            onChoosePictureClick = { close(onChoosePictureClick) },
            onChooseFromCloudDriveClick = { close(onChooseFromCloudDriveClick) },
            onDeletePictureClick = { close(onDeletePictureClick) },
        )
    }
}

/**
 * Options of [EditProfilePictureBottomSheet]. It is separate from the sheet so that previews and
 * tests can show it without the window of the modal sheet.
 */
@Composable
internal fun EditProfilePictureSheetContent(
    canChooseFromCloudDrive: Boolean,
    canDeletePicture: Boolean,
    onTakePictureClick: () -> Unit,
    onChoosePictureClick: () -> Unit,
    onChooseFromCloudDriveClick: () -> Unit,
    onDeletePictureClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        PictureOption(
            modifier = Modifier.testTag(EDIT_PROFILE_PICTURE_TAKE_TAG),
            text = stringResource(sharedR.string.edit_profile_take_picture_option),
            icon = IconPack.Medium.Thin.Outline.Camera,
            onClick = onTakePictureClick,
        )
        PictureOption(
            modifier = Modifier.testTag(EDIT_PROFILE_PICTURE_CHOOSE_TAG),
            text = stringResource(sharedR.string.edit_profile_choose_picture_option),
            icon = IconPack.Medium.Thin.Outline.Image01,
            onClick = onChoosePictureClick,
        )
        if (canChooseFromCloudDrive) {
            PictureOption(
                modifier = Modifier.testTag(EDIT_PROFILE_PICTURE_CLOUD_DRIVE_TAG),
                text = stringResource(sharedR.string.edit_profile_choose_picture_from_cloud_drive_option),
                icon = IconPack.Medium.Thin.Outline.Cloud,
                onClick = onChooseFromCloudDriveClick,
            )
        }
        if (canDeletePicture) {
            SubtleDivider(modifier = Modifier.padding(start = OPTION_DIVIDER_START_PADDING))
            PictureOption(
                modifier = Modifier.testTag(EDIT_PROFILE_PICTURE_DELETE_TAG),
                text = stringResource(sharedR.string.edit_profile_delete_picture_option),
                icon = IconPack.Medium.Thin.Outline.X,
                isDestructive = true,
                onClick = onDeletePictureClick,
            )
        }
    }
}

@Composable
private fun PictureOption(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
) {
    FlexibleLineListItem(
        modifier = modifier,
        title = text,
        titleMaxLines = 1,
        titleTextColor = if (isDestructive) TextColor.Error else TextColor.Primary,
        leadingElement = {
            MegaIcon(
                painter = rememberVectorPainter(icon),
                tint = if (isDestructive) IconColor.Brand else IconColor.Secondary,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        },
        onClickListener = onClick,
    )
}

@CombinedThemePreviews
@Composable
private fun EditProfilePictureSheetContentAllOptionsPreview() {
    AndroidThemeForPreviews {
        EditProfilePictureSheetContentForPreview(
            canChooseFromCloudDrive = true,
            canDeletePicture = true,
        )
    }
}

@CombinedThemePreviews
@Composable
private fun EditProfilePictureSheetContentNoPicturePreview() {
    AndroidThemeForPreviews {
        EditProfilePictureSheetContentForPreview(
            canChooseFromCloudDrive = false,
            canDeletePicture = false,
        )
    }
}

@Composable
internal fun EditProfilePictureSheetContentForPreview(
    canChooseFromCloudDrive: Boolean,
    canDeletePicture: Boolean,
) {
    EditProfilePictureSheetContent(
        canChooseFromCloudDrive = canChooseFromCloudDrive,
        canDeletePicture = canDeletePicture,
        onTakePictureClick = {},
        onChoosePictureClick = {},
        onChooseFromCloudDriveClick = {},
        onDeletePictureClick = {},
    )
}

private val OPTION_DIVIDER_START_PADDING = 72.dp

internal const val EDIT_PROFILE_PICTURE_SHEET_TAG = "edit_profile_picture_sheet"
internal const val EDIT_PROFILE_PICTURE_TAKE_TAG = "edit_profile_picture_sheet:option_take_picture"
internal const val EDIT_PROFILE_PICTURE_CHOOSE_TAG = "edit_profile_picture_sheet:option_choose_picture"
internal const val EDIT_PROFILE_PICTURE_CLOUD_DRIVE_TAG =
    "edit_profile_picture_sheet:option_choose_from_cloud_drive"
internal const val EDIT_PROFILE_PICTURE_DELETE_TAG = "edit_profile_picture_sheet:option_delete_picture"
