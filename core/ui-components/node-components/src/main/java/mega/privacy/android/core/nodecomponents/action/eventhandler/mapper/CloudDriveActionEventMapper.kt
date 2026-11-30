package mega.privacy.android.core.nodecomponents.action.eventhandler.mapper

import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.eventhandler.NodeMenuActionSource
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToAlbumMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToHomeScreenMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.AddToMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.AvailableOfflineMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.CopyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DeletePermanentlyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DisputeTakeDownMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.DownloadMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.EditMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.FavouriteMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.GetLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.HideMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.InfoMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.LabelMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.LeaveShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ManageLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ManageShareFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.MoveMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.OpenLocationMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.OpenWithMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.PauseSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveFavouriteMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveLinkMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveOfflineMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RemoveShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RenameMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.RestoreMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ResumeSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SendToChatMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareFolderMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ShareMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SlideshowMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopBackupMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.StopSyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.SyncMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.TrashMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.UnhideMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.VerifyMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.VersionsMenuAction
import mega.privacy.android.core.nodecomponents.menu.menuaction.ViewInFolderMenuAction
import mega.privacy.mobile.analytics.core.event.identifier.EventIdentifier
import mega.privacy.mobile.analytics.event.AddToAlbumMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveAddToHomeScreenMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveAddToMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveCopyMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveDeletePermanentlyMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveDisputeTakeDownMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveEditMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveFavouriteMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveGetLinkMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveHideMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveInfoMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveLabelMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveLeaveShareMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveMakeAvailableOfflineMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveManageLinkMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveManageSharedFolderMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveMoveMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveMoveToRubbishBinMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveOpenLocationMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveOpenWithMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDrivePauseSyncMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveRemoveFavouriteMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveRemoveLinkMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveRemoveOfflineMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveRemoveShareMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveRenameMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveRestoreMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveResumeSyncMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveSaveToDeviceMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionAddToAlbumMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionAddToMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionCopyMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionDisputeTakeDownMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionDownloadMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionFavouriteMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionGetLinkMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionHideMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionLabelMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionMakeAvailableOfflineMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionManageLinkMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionMoveMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionMoveToRubbishBinMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionRemoveFavouriteMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionRemoveLinkMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionRemoveOfflineMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionRemoveShareMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionRenameMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionSendToChatMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionShareFolderMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionShareMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSelectionUnhideMenuToolbarEvent
import mega.privacy.mobile.analytics.event.CloudDriveSendToChatMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveShareFolderMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveShareMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveSlideshowMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveStopBackupMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveStopSyncMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveSyncMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveUnhideMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveVerifyUserMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveVersionsMenuItemEvent
import mega.privacy.mobile.analytics.event.CloudDriveViewInFolderMenuItemEvent
import javax.inject.Inject

/**
 * Maps a Cloud Drive node action to the analytics event of the menu surface it was tapped on.
 */
class CloudDriveActionEventMapper @Inject constructor() {

    /**
     * @param menuAction The action the user tapped.
     * @param source The menu surface the action was tapped on.
     * @return The event to send, or null when the action has no event on that surface.
     */
    operator fun invoke(menuAction: MenuAction, source: NodeMenuActionSource): EventIdentifier? =
        when (source) {
            NodeMenuActionSource.BottomSheet -> bottomSheetEvent(menuAction)
            NodeMenuActionSource.SelectionToolbar -> selectionToolbarEvent(menuAction)
        }

    private fun bottomSheetEvent(menuAction: MenuAction): EventIdentifier? = when (menuAction) {
        is InfoMenuAction -> CloudDriveInfoMenuItemEvent
        is FavouriteMenuAction -> CloudDriveFavouriteMenuItemEvent
        is RemoveFavouriteMenuAction -> CloudDriveRemoveFavouriteMenuItemEvent
        is LabelMenuAction -> CloudDriveLabelMenuItemEvent
        is AvailableOfflineMenuAction -> CloudDriveMakeAvailableOfflineMenuItemEvent
        is RemoveOfflineMenuAction -> CloudDriveRemoveOfflineMenuItemEvent
        is AddToHomeScreenMenuAction -> CloudDriveAddToHomeScreenMenuItemEvent
        is GetLinkMenuAction -> CloudDriveGetLinkMenuItemEvent
        is ManageLinkMenuAction -> CloudDriveManageLinkMenuItemEvent
        is RemoveLinkMenuAction -> CloudDriveRemoveLinkMenuItemEvent
        is ShareFolderMenuAction -> CloudDriveShareFolderMenuItemEvent
        is ManageShareFolderMenuAction -> CloudDriveManageSharedFolderMenuItemEvent
        is RemoveShareMenuAction -> CloudDriveRemoveShareMenuItemEvent
        is RenameMenuAction -> CloudDriveRenameMenuItemEvent
        is HideMenuAction -> CloudDriveHideMenuItemEvent
        is UnhideMenuAction -> CloudDriveUnhideMenuItemEvent
        is AddToAlbumMenuAction -> AddToAlbumMenuItemEvent
        is AddToMenuAction -> CloudDriveAddToMenuItemEvent
        is MoveMenuAction -> CloudDriveMoveMenuItemEvent
        is CopyMenuAction -> CloudDriveCopyMenuItemEvent
        is TrashMenuAction -> CloudDriveMoveToRubbishBinMenuItemEvent
        is SyncMenuAction -> CloudDriveSyncMenuItemEvent
        is PauseSyncMenuAction, is PauseBackupMenuAction -> CloudDrivePauseSyncMenuItemEvent
        is ResumeSyncMenuAction, is ResumeBackupMenuAction -> CloudDriveResumeSyncMenuItemEvent
        is StopSyncMenuAction -> CloudDriveStopSyncMenuItemEvent
        is StopBackupMenuAction -> CloudDriveStopBackupMenuItemEvent
        is DownloadMenuAction -> CloudDriveSaveToDeviceMenuItemEvent
        is ShareMenuAction -> CloudDriveShareMenuItemEvent
        is SendToChatMenuAction -> CloudDriveSendToChatMenuItemEvent
        is OpenWithMenuAction -> CloudDriveOpenWithMenuItemEvent
        is EditMenuAction -> CloudDriveEditMenuItemEvent
        is VersionsMenuAction -> CloudDriveVersionsMenuItemEvent
        is VerifyMenuAction -> CloudDriveVerifyUserMenuItemEvent
        is DisputeTakeDownMenuAction -> CloudDriveDisputeTakeDownMenuItemEvent
        is LeaveShareMenuAction -> CloudDriveLeaveShareMenuItemEvent
        is OpenLocationMenuAction -> CloudDriveOpenLocationMenuItemEvent
        is ViewInFolderMenuAction -> CloudDriveViewInFolderMenuItemEvent
        is RestoreMenuAction -> CloudDriveRestoreMenuItemEvent
        is DeletePermanentlyMenuAction -> CloudDriveDeletePermanentlyMenuItemEvent
        is SlideshowMenuAction -> CloudDriveSlideshowMenuItemEvent
        else -> null
    }

    private fun selectionToolbarEvent(menuAction: MenuAction): EventIdentifier? =
        when (menuAction) {
            is CopyMenuAction -> CloudDriveSelectionCopyMenuToolbarEvent
            is HideMenuAction -> CloudDriveSelectionHideMenuToolbarEvent
            is MoveMenuAction -> CloudDriveSelectionMoveMenuToolbarEvent
            is TrashMenuAction -> CloudDriveSelectionMoveToRubbishBinMenuToolbarEvent
            is ManageLinkMenuAction -> CloudDriveSelectionManageLinkMenuToolbarEvent
            is DownloadMenuAction -> CloudDriveSelectionDownloadMenuToolbarEvent
            is UnhideMenuAction -> CloudDriveSelectionUnhideMenuToolbarEvent
            is RenameMenuAction -> CloudDriveSelectionRenameMenuToolbarEvent
            is GetLinkMenuAction -> CloudDriveSelectionGetLinkMenuToolbarEvent
            is RemoveLinkMenuAction -> CloudDriveSelectionRemoveLinkMenuToolbarEvent
            is SendToChatMenuAction -> CloudDriveSelectionSendToChatMenuToolbarEvent
            is ShareFolderMenuAction -> CloudDriveSelectionShareFolderMenuToolbarEvent
            is RemoveShareMenuAction -> CloudDriveSelectionRemoveShareMenuToolbarEvent
            is DisputeTakeDownMenuAction -> CloudDriveSelectionDisputeTakeDownMenuToolbarEvent
            is ShareMenuAction -> CloudDriveSelectionShareMenuToolbarEvent
            is AddToMenuAction -> CloudDriveSelectionAddToMenuToolbarEvent
            is AddToAlbumMenuAction -> CloudDriveSelectionAddToAlbumMenuToolbarEvent
            is LabelMenuAction -> CloudDriveSelectionLabelMenuToolbarEvent
            is FavouriteMenuAction -> CloudDriveSelectionFavouriteMenuToolbarEvent
            is RemoveFavouriteMenuAction -> CloudDriveSelectionRemoveFavouriteMenuToolbarEvent
            is AvailableOfflineMenuAction -> CloudDriveSelectionMakeAvailableOfflineMenuToolbarEvent
            is RemoveOfflineMenuAction -> CloudDriveSelectionRemoveOfflineMenuToolbarEvent
            else -> null
        }
}
