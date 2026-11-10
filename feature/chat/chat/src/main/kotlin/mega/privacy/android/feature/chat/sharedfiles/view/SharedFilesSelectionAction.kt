package mega.privacy.android.feature.chat.sharedfiles.view

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import mega.android.core.ui.model.menu.MenuActionString
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Actions shown in selection mode of the chat shared files screen, for the selected messages.
 */
internal sealed class SharedFilesSelectionAction(
    icon: ImageVector,
    @StringRes descriptionRes: Int,
    testTag: String,
) : MenuActionString(icon, descriptionRes, testTag) {

    /**
     * Downloads the files to the device.
     */
    data object Download : SharedFilesSelectionAction(
        icon = IconPack.Medium.Thin.Outline.Download,
        descriptionRes = sharedR.string.general_save_to_device,
        testTag = "shared_files_selection_action:download",
    )

    /**
     * Makes the file available offline.
     */
    data object SaveOffline : SharedFilesSelectionAction(
        icon = IconPack.Medium.Thin.Outline.ArrowDownCircle,
        descriptionRes = sharedR.string.file_properties_available_offline,
        testTag = "shared_files_selection_action:save_offline",
    )

    /**
     * Copies the files to the cloud drive.
     */
    data object Import : SharedFilesSelectionAction(
        icon = IconPack.Medium.Thin.Outline.CloudUpload,
        descriptionRes = sharedR.string.add_to_cloud,
        testTag = "shared_files_selection_action:import",
    )

    /**
     * Forwards the messages to other chats.
     */
    data object Forward : SharedFilesSelectionAction(
        icon = IconPack.Medium.Thin.Outline.CornerUpRight,
        descriptionRes = sharedR.string.forward_menu_item,
        testTag = "shared_files_selection_action:forward",
    )

    /**
     * Removes the messages from the chat.
     */
    data object Remove : SharedFilesSelectionAction(
        icon = IconPack.Medium.Thin.Outline.X,
        descriptionRes = sharedR.string.general_remove,
        testTag = "shared_files_selection_action:remove",
    )
}
