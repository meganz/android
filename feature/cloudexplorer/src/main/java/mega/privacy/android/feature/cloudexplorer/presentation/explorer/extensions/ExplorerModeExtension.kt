package mega.privacy.android.feature.cloudexplorer.presentation.explorer.extensions

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import mega.privacy.android.domain.entity.cloudexplorer.ExplorerMode
import mega.privacy.android.domain.entity.home.PinnedHomeItem
import mega.privacy.android.domain.entity.shares.AccessPermission
import mega.privacy.android.shared.resources.R as sharedR

/**
 * Presentation-layer extension properties for [ExplorerMode].
 *
 * These extensions map each explorer mode to the appropriate UI string resources
 * used in the explorer screen's top bar title and primary action button.
 */

/**
 * The string resource ID for the top app bar title.
 *
 * File-picker modes (e.g., [ExplorerMode.ShareFilesToChat]) show a "selected" title.
 * Folder-picker modes that place content show a "select destination" title, while those
 * that configure a folder (Camera Uploads, Sync, Stop backup) show a "choose folder" title.
 */
@get:StringRes
val ExplorerMode.titleStringId: Int
    get() = when (this) {
        ExplorerMode.ShareFilesToChat,
        ExplorerMode.AddVideosToPlaylist,
            -> sharedR.string.video_section_video_selected_top_bar_title

        ExplorerMode.PinToHome -> sharedR.string.home_pinned_choose_files_and_folders
        ExplorerMode.SelectProfilePicture -> sharedR.string.cloud_explorer_choose_picture_title

        ExplorerMode.SelectCUFolder,
        ExplorerMode.SelectSyncFolder,
        ExplorerMode.SelectStopBackupDestination,
            -> sharedR.string.cloud_explorer_choose_folder_title

        else -> sharedR.string.cloud_explorer_select_destination_title
    }

/**
 * The string resource ID for the primary action button label.
 *
 * Each mode maps to the verb that best describes its action:
 * upload, send, move, copy, save, or add.
 */
@get:StringRes
val ExplorerMode.actionStringId: Int
    get() = when (this) {
        ExplorerMode.ShareFilesToMega,
        ExplorerMode.ShareTextToMega,
        ExplorerMode.ShareURLToMega,
        ExplorerMode.SaveScannedDocument,
            -> sharedR.string.general_upload_label

        ExplorerMode.ShareFilesToChat -> sharedR.string.context_send
        ExplorerMode.Move, ExplorerMode.SelectStopBackupDestination -> sharedR.string.general_move
        ExplorerMode.Copy -> sharedR.string.general_copy
        ExplorerMode.SelectCUFolder, ExplorerMode.SelectSyncFolder -> sharedR.string.cloud_explorer_use_this_folder_button

        ExplorerMode.Import,
        ExplorerMode.AlbumImport,
            -> sharedR.string.general_action_save

        ExplorerMode.AddVideosToPlaylist -> sharedR.string.video_to_playlist_add_button
        ExplorerMode.PinToHome -> sharedR.string.home_pinned_pin_button
        ExplorerMode.SelectProfilePicture -> sharedR.string.general_dialog_choose_button
    }

/**
 * The snackbar shown when the user taps a row that the selection limit disabled, or null for a
 * mode without a limit.
 */
@Composable
fun ExplorerMode.selectionLimitReachedMessage(): String? = when (this) {
    ExplorerMode.PinToHome ->
        stringResource(sharedR.string.home_pinned_limit_reached, PinnedHomeItem.MAX_ITEMS)

    else -> null
}

/**
 * The access that a folder of an incoming share must have to stay open in the explorer. A folder
 * picker writes into the open folder, so it needs the same access as the Incoming shares list
 * requires to open a share. Other modes only read the folder.
 */
internal val ExplorerMode.requiredShareAccess: AccessPermission
    get() = when {
        !isFolderPicker -> AccessPermission.READ
        requiresFullAccessShares -> AccessPermission.FULL
        else -> AccessPermission.READWRITE
    }
