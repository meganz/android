package mega.privacy.android.core.nodecomponents.action.eventhandler.mapper

import com.google.common.truth.Truth.assertThat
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
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito.mock
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CloudDriveActionEventMapperTest {

    private val underTest = CloudDriveActionEventMapper()

    @ParameterizedTest(name = "{0}")
    @MethodSource("bottomSheetEvents")
    fun `test that invoke returns the bottom sheet event when the source is BottomSheet`(
        actionClass: Class<out MenuAction>,
        expected: EventIdentifier,
    ) {
        val result = underTest(mock(actionClass), NodeMenuActionSource.BottomSheet)

        assertThat(result).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("selectionToolbarEvents")
    fun `test that invoke returns the selection toolbar event when the source is SelectionToolbar`(
        actionClass: Class<out MenuAction>,
        expected: EventIdentifier,
    ) {
        val result = underTest(mock(actionClass), NodeMenuActionSource.SelectionToolbar)

        assertThat(result).isEqualTo(expected)
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(NodeMenuActionSource::class)
    fun `test that invoke returns null when the action has no event`(
        source: NodeMenuActionSource,
    ) {
        val result = underTest(mock<MenuAction>(), source)

        assertThat(result).isNull()
    }

    @Test
    fun `test that invoke returns null when the source is SelectionToolbar and the action is only in the bottom sheet`() {
        val result = underTest(mock<InfoMenuAction>(), NodeMenuActionSource.SelectionToolbar)

        assertThat(result).isNull()
    }

    @Test
    fun `test that invoke returns a different event for each source when the action is on both surfaces`() {
        val action = mock<CopyMenuAction>()

        assertThat(underTest(action, NodeMenuActionSource.BottomSheet))
            .isEqualTo(CloudDriveCopyMenuItemEvent)
        assertThat(underTest(action, NodeMenuActionSource.SelectionToolbar))
            .isEqualTo(CloudDriveSelectionCopyMenuToolbarEvent)
    }

    private fun bottomSheetEvents() = listOf(
        Arguments.of(InfoMenuAction::class.java, CloudDriveInfoMenuItemEvent),
        Arguments.of(FavouriteMenuAction::class.java, CloudDriveFavouriteMenuItemEvent),
        Arguments.of(
            RemoveFavouriteMenuAction::class.java,
            CloudDriveRemoveFavouriteMenuItemEvent
        ),
        Arguments.of(LabelMenuAction::class.java, CloudDriveLabelMenuItemEvent),
        Arguments.of(
            AvailableOfflineMenuAction::class.java,
            CloudDriveMakeAvailableOfflineMenuItemEvent
        ),
        Arguments.of(RemoveOfflineMenuAction::class.java, CloudDriveRemoveOfflineMenuItemEvent),
        Arguments.of(
            AddToHomeScreenMenuAction::class.java,
            CloudDriveAddToHomeScreenMenuItemEvent
        ),
        Arguments.of(GetLinkMenuAction::class.java, CloudDriveGetLinkMenuItemEvent),
        Arguments.of(ManageLinkMenuAction::class.java, CloudDriveManageLinkMenuItemEvent),
        Arguments.of(RemoveLinkMenuAction::class.java, CloudDriveRemoveLinkMenuItemEvent),
        Arguments.of(ShareFolderMenuAction::class.java, CloudDriveShareFolderMenuItemEvent),
        Arguments.of(
            ManageShareFolderMenuAction::class.java,
            CloudDriveManageSharedFolderMenuItemEvent
        ),
        Arguments.of(RemoveShareMenuAction::class.java, CloudDriveRemoveShareMenuItemEvent),
        Arguments.of(RenameMenuAction::class.java, CloudDriveRenameMenuItemEvent),
        Arguments.of(HideMenuAction::class.java, CloudDriveHideMenuItemEvent),
        Arguments.of(UnhideMenuAction::class.java, CloudDriveUnhideMenuItemEvent),
        Arguments.of(AddToAlbumMenuAction::class.java, AddToAlbumMenuItemEvent),
        Arguments.of(AddToMenuAction::class.java, CloudDriveAddToMenuItemEvent),
        Arguments.of(MoveMenuAction::class.java, CloudDriveMoveMenuItemEvent),
        Arguments.of(CopyMenuAction::class.java, CloudDriveCopyMenuItemEvent),
        Arguments.of(TrashMenuAction::class.java, CloudDriveMoveToRubbishBinMenuItemEvent),
        Arguments.of(SyncMenuAction::class.java, CloudDriveSyncMenuItemEvent),
        Arguments.of(PauseSyncMenuAction::class.java, CloudDrivePauseSyncMenuItemEvent),
        Arguments.of(ResumeSyncMenuAction::class.java, CloudDriveResumeSyncMenuItemEvent),
        Arguments.of(PauseBackupMenuAction::class.java, CloudDrivePauseSyncMenuItemEvent),
        Arguments.of(ResumeBackupMenuAction::class.java, CloudDriveResumeSyncMenuItemEvent),
        Arguments.of(StopSyncMenuAction::class.java, CloudDriveStopSyncMenuItemEvent),
        Arguments.of(StopBackupMenuAction::class.java, CloudDriveStopBackupMenuItemEvent),
        Arguments.of(DownloadMenuAction::class.java, CloudDriveSaveToDeviceMenuItemEvent),
        Arguments.of(ShareMenuAction::class.java, CloudDriveShareMenuItemEvent),
        Arguments.of(SendToChatMenuAction::class.java, CloudDriveSendToChatMenuItemEvent),
        Arguments.of(OpenWithMenuAction::class.java, CloudDriveOpenWithMenuItemEvent),
        Arguments.of(EditMenuAction::class.java, CloudDriveEditMenuItemEvent),
        Arguments.of(VersionsMenuAction::class.java, CloudDriveVersionsMenuItemEvent),
        Arguments.of(VerifyMenuAction::class.java, CloudDriveVerifyUserMenuItemEvent),
        Arguments.of(
            DisputeTakeDownMenuAction::class.java,
            CloudDriveDisputeTakeDownMenuItemEvent
        ),
        Arguments.of(LeaveShareMenuAction::class.java, CloudDriveLeaveShareMenuItemEvent),
        Arguments.of(OpenLocationMenuAction::class.java, CloudDriveOpenLocationMenuItemEvent),
        Arguments.of(ViewInFolderMenuAction::class.java, CloudDriveViewInFolderMenuItemEvent),
        Arguments.of(RestoreMenuAction::class.java, CloudDriveRestoreMenuItemEvent),
        Arguments.of(
            DeletePermanentlyMenuAction::class.java,
            CloudDriveDeletePermanentlyMenuItemEvent
        ),
        Arguments.of(SlideshowMenuAction::class.java, CloudDriveSlideshowMenuItemEvent),
    )

    private fun selectionToolbarEvents() = listOf(
        Arguments.of(CopyMenuAction::class.java, CloudDriveSelectionCopyMenuToolbarEvent),
        Arguments.of(HideMenuAction::class.java, CloudDriveSelectionHideMenuToolbarEvent),
        Arguments.of(MoveMenuAction::class.java, CloudDriveSelectionMoveMenuToolbarEvent),
        Arguments.of(
            TrashMenuAction::class.java,
            CloudDriveSelectionMoveToRubbishBinMenuToolbarEvent
        ),
        Arguments.of(
            ManageLinkMenuAction::class.java,
            CloudDriveSelectionManageLinkMenuToolbarEvent
        ),
        Arguments.of(DownloadMenuAction::class.java, CloudDriveSelectionDownloadMenuToolbarEvent),
        Arguments.of(UnhideMenuAction::class.java, CloudDriveSelectionUnhideMenuToolbarEvent),
        Arguments.of(RenameMenuAction::class.java, CloudDriveSelectionRenameMenuToolbarEvent),
        Arguments.of(GetLinkMenuAction::class.java, CloudDriveSelectionGetLinkMenuToolbarEvent),
        Arguments.of(
            RemoveLinkMenuAction::class.java,
            CloudDriveSelectionRemoveLinkMenuToolbarEvent
        ),
        Arguments.of(
            SendToChatMenuAction::class.java,
            CloudDriveSelectionSendToChatMenuToolbarEvent
        ),
        Arguments.of(
            ShareFolderMenuAction::class.java,
            CloudDriveSelectionShareFolderMenuToolbarEvent
        ),
        Arguments.of(
            RemoveShareMenuAction::class.java,
            CloudDriveSelectionRemoveShareMenuToolbarEvent
        ),
        Arguments.of(
            DisputeTakeDownMenuAction::class.java,
            CloudDriveSelectionDisputeTakeDownMenuToolbarEvent
        ),
        Arguments.of(ShareMenuAction::class.java, CloudDriveSelectionShareMenuToolbarEvent),
        Arguments.of(AddToMenuAction::class.java, CloudDriveSelectionAddToMenuToolbarEvent),
        Arguments.of(
            AddToAlbumMenuAction::class.java,
            CloudDriveSelectionAddToAlbumMenuToolbarEvent
        ),
        Arguments.of(LabelMenuAction::class.java, CloudDriveSelectionLabelMenuToolbarEvent),
        Arguments.of(
            FavouriteMenuAction::class.java,
            CloudDriveSelectionFavouriteMenuToolbarEvent
        ),
        Arguments.of(
            RemoveFavouriteMenuAction::class.java,
            CloudDriveSelectionRemoveFavouriteMenuToolbarEvent
        ),
        Arguments.of(
            AvailableOfflineMenuAction::class.java,
            CloudDriveSelectionMakeAvailableOfflineMenuToolbarEvent
        ),
        Arguments.of(
            RemoveOfflineMenuAction::class.java,
            CloudDriveSelectionRemoveOfflineMenuToolbarEvent
        ),
    )
}
