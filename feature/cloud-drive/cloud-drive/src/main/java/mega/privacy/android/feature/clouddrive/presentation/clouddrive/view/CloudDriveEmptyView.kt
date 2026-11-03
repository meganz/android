package mega.privacy.android.feature.clouddrive.presentation.clouddrive.view

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import mega.android.core.ui.components.MegaText
import mega.android.core.ui.components.button.PrimaryFilledButton
import mega.android.core.ui.components.image.MegaIcon
import mega.android.core.ui.components.state.EmptyStateView
import mega.android.core.ui.components.text.SpannableText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.theme.AppTheme
import mega.android.core.ui.theme.values.IconColor
import mega.android.core.ui.theme.values.TextColor
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.icon.pack.R as iconPackR
import mega.privacy.android.shared.resources.R as sharedR

@Composable
fun CloudDriveEmptyView(
    onAddItemsClicked: () -> Unit,
    modifier: Modifier = Modifier,
    isRootCloudDrive: Boolean = false,
    showAddItems: Boolean = true,
    onImportFromAnotherCloudClicked: (() -> Unit)? = null,
) {
    val illustrationId = if (isRootCloudDrive) {
        iconPackR.drawable.ic_usp_2
    } else {
        iconPackR.drawable.ic_empty_folder
    }

    val titleId = if (isRootCloudDrive) {
        sharedR.string.context_empty_cloud_drive_title
    } else {
        sharedR.string.context_empty_folder_title
    }

    EmptyStateView(
        imagePainter = painterResource(id = illustrationId),
        title = stringResource(titleId),
        modifier = modifier.testTag(EMPTY_VIEW_TAG),
        description = if (showAddItems) {
            SpannableText(stringResource(sharedR.string.context_empty_cloud_drive_description))
        } else {
            null
        },
        primaryAction = if (showAddItems) {
            @Composable {
                if (showAddItems) {
                    PrimaryFilledButton(
                        modifier = Modifier
                            .wrapContentSize()
                            .testTag(ADD_ITEMS_BUTTON_TAG),
                        text = stringResource(sharedR.string.album_content_action_add_items),
                        leadingIcon = rememberVectorPainter(IconPack.Medium.Thin.Outline.Plus),
                        onClick = onAddItemsClicked
                    )
                }
            }
        } else {
            null
        },
        secondaryAction = onImportFromAnotherCloudClicked?.takeIf { showAddItems }?.let { onClick ->
            @Composable { ImportFromAnotherCloudLink(onClick = onClick) }
        },
    )
}

@Composable
internal fun ImportFromAnotherCloudLink(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.testTag(IMPORT_FROM_ANOTHER_CLOUD_LINK_TAG),
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MegaIcon(
                imageVector = IconPack.Medium.Thin.Outline.Cloud,
                tint = IconColor.Primary,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(24.dp),
            )
            MegaText(
                text = stringResource(sharedR.string.upload_bottom_sheet_action_import_from_another_cloud),
                textColor = TextColor.Primary,
                style = AppTheme.typography.labelLarge.copy(
                    textDecoration = TextDecoration.Underline,
                ),
            )
        }
    }
}


@CombinedThemePreviews
@Preview(
    name = "Landscape",
    showBackground = true,
    device = "spec:parent=pixel_5,orientation=landscape"
)
@Composable
private fun CloudDriveEmptyViewPreview() {
    AndroidThemeForPreviews {
        CloudDriveEmptyView(
            isRootCloudDrive = true,
            onAddItemsClicked = { },
            onImportFromAnotherCloudClicked = { },
        )
    }
}

@CombinedThemePreviews
@Preview(
    name = "Landscape",
    showBackground = true,
    device = "spec:parent=pixel_5,orientation=landscape"
)
@Composable
private fun FolderEmptyViewPreview() {
    AndroidThemeForPreviews {
        CloudDriveEmptyView(
            isRootCloudDrive = false,
            onAddItemsClicked = { }
        )
    }
}

@CombinedThemePreviews
@Preview(
    name = "Landscape",
    showBackground = true,
    device = "spec:parent=pixel_5,orientation=landscape"
)
@Composable
private fun FolderEmptyNoWritePermissionViewPreview() {
    AndroidThemeForPreviews {
        CloudDriveEmptyView(
            isRootCloudDrive = false,
            showAddItems = false,
            onAddItemsClicked = { }
        )
    }
}

internal const val EMPTY_VIEW_TAG = "cloud_drive_empty_view:empty_state"
internal const val ADD_ITEMS_BUTTON_TAG = "cloud_drive_empty_view:add_items_button"
internal const val IMPORT_FROM_ANOTHER_CLOUD_LINK_TAG =
    "cloud_drive_empty_view:import_from_another_cloud_link"
