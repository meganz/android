package mega.privacy.android.core.nodecomponents.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.ElementsIntoSet
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.menu.menuitem.AddToAlbumBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.AddToHomeScreenBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.AddToBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.AddToPlaylistBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.AvailableOfflineBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.CopyBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.DeletePermanentlyBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.DisputeTakeDownBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.DownloadBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.EditBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.FavouriteBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.GetLinkBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.HideBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.InfoBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.LabelBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.LeaveShareBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ManageLinkBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ManageShareFolderBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.MoveBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.OfflineShareBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.OpenLocationBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.OpenWithBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.PauseBackupBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.PauseSyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveAvailableOfflineBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveBackupFolderBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveFavouriteBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveLinkBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveRecentlyWatchedVideoBottomSheetItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RemoveShareBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RenameBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.RestoreBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ResumeBackupBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ResumeSyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.SaveToMegaBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.SendToChatBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ShareBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ShareFolderBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.SlideshowBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.StopBackupBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.StopSyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.SyncBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.TrashBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.UnhideBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.VerifyBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.VersionsBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ViewInFolderBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.menuitem.ZipFileShareBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.qualifier.Backups
import mega.privacy.android.core.nodecomponents.qualifier.Chat
import mega.privacy.android.core.nodecomponents.qualifier.CloudDrive
import mega.privacy.android.core.nodecomponents.qualifier.MediaPlayerDefault
import mega.privacy.android.core.nodecomponents.qualifier.MediaPlayerImageViewer
import mega.privacy.android.core.nodecomponents.qualifier.MediaPlayerVersions
import mega.privacy.android.core.nodecomponents.qualifier.MediaPlayerZipFile
import mega.privacy.android.core.nodecomponents.qualifier.FileLink
import mega.privacy.android.core.nodecomponents.qualifier.FolderLink
import mega.privacy.android.core.nodecomponents.qualifier.IncomingShares
import mega.privacy.android.core.nodecomponents.qualifier.Links
import mega.privacy.android.core.nodecomponents.qualifier.Offline
import mega.privacy.android.core.nodecomponents.qualifier.OutgoingShares
import mega.privacy.android.core.nodecomponents.qualifier.RubbishBin
import mega.privacy.android.core.nodecomponents.qualifier.Versions
import mega.privacy.android.core.nodecomponents.qualifier.VideoPlaylist
import mega.privacy.android.core.nodecomponents.qualifier.VideoRecentlyWatched
import mega.privacy.android.core.nodecomponents.qualifier.Videos
import javax.inject.Singleton

/**
 * Toolbar module
 *
 * Handles the toolbar option inject based on the selected screen
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class NodeActionsBottomSheetModule {

    companion object {

        /**
         * Provide bottom sheet menu items shared across all node source sections
         */
        @Provides
        @BaseShareMenuItems
        @Singleton
        fun provideBaseShareMenuItems(
            availableOfflineMenuAction: AvailableOfflineBottomSheetMenuItem,
            removeOfflineMenuAction: RemoveAvailableOfflineBottomSheetMenuItem,
            copyMenuAction: CopyBottomSheetMenuItem,
            deletePermanentlyMenuAction: DeletePermanentlyBottomSheetMenuItem,
            disputeTakeDownMenuAction: DisputeTakeDownBottomSheetMenuItem,
            downloadMenuAction: DownloadBottomSheetMenuItem,
            favouriteMenuAction: FavouriteBottomSheetMenuItem,
            removeFavouriteMenuAction: RemoveFavouriteBottomSheetMenuItem,
            getLinkMenuAction: GetLinkBottomSheetMenuItem,
            infoMenuAction: InfoBottomSheetMenuItem,
            labelMenuAction: LabelBottomSheetMenuItem,
            leaveShareMenuAction: LeaveShareBottomSheetMenuItem,
            manageLinkMenuAction: ManageLinkBottomSheetMenuItem,
            manageShareFolderBottomSheetMenuItem: ManageShareFolderBottomSheetMenuItem,
            openLocationMenuAction: OpenLocationBottomSheetMenuItem,
            openWithMenuAction: OpenWithBottomSheetMenuItem,
            removeLinkMenuAction: RemoveLinkBottomSheetMenuItem,
            removeShareMenuAction: RemoveShareBottomSheetMenuItem,
            renameMenuAction: RenameBottomSheetMenuItem,
            restoreMenuAction: RestoreBottomSheetMenuItem,
            sendToChatMenuAction: SendToChatBottomSheetMenuItem,
            shareMenuAction: ShareBottomSheetMenuItem,
            trashMenuAction: TrashBottomSheetMenuItem,
            verifyMenuAction: VerifyBottomSheetMenuItem,
            versionsMenuAction: VersionsBottomSheetMenuItem,
            viewInFolderMenuAction: ViewInFolderBottomSheetMenuItem,
            addToHomeScreenMenuAction: AddToHomeScreenBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> = setOf(
            availableOfflineMenuAction,
            removeOfflineMenuAction,
            copyMenuAction,
            deletePermanentlyMenuAction,
            disputeTakeDownMenuAction,
            downloadMenuAction,
            favouriteMenuAction,
            removeFavouriteMenuAction,
            getLinkMenuAction,
            infoMenuAction,
            labelMenuAction,
            leaveShareMenuAction,
            manageLinkMenuAction,
            manageShareFolderBottomSheetMenuItem,
            openLocationMenuAction,
            openWithMenuAction,
            removeLinkMenuAction,
            removeShareMenuAction,
            renameMenuAction,
            restoreMenuAction,
            sendToChatMenuAction,
            shareMenuAction,
            trashMenuAction,
            verifyMenuAction,
            versionsMenuAction,
            viewInFolderMenuAction,
            addToHomeScreenMenuAction,
        )

        /**
         * Provide cloudDrive toolbar options
         */
        @Provides
        @ElementsIntoSet
        @CloudDrive
        @Singleton
        fun provideCloudDriveBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            editMenuAction: EditBottomSheetMenuItem,
            moveMenuAction: MoveBottomSheetMenuItem,
            hideMenuAction: HideBottomSheetMenuItem,
            unhideMenuAction: UnhideBottomSheetMenuItem,
            shareFolderMenuAction: ShareFolderBottomSheetMenuItem,
            slideshowMenuAction: SlideshowBottomSheetMenuItem,
            syncBottomSheetMenuItem: SyncBottomSheetMenuItem,
            addToBottomSheetMenuItem: AddToBottomSheetMenuItem,
            addToAlbumBottomSheetMenuItem: AddToAlbumBottomSheetMenuItem,
            pauseSyncBottomSheetMenuItem: PauseSyncBottomSheetMenuItem,
            resumeSyncBottomSheetMenuItem: ResumeSyncBottomSheetMenuItem,
            pauseBackupBottomSheetMenuItem: PauseBackupBottomSheetMenuItem,
            resumeBackupBottomSheetMenuItem: ResumeBackupBottomSheetMenuItem,
            stopSyncBottomSheetMenuItem: StopSyncBottomSheetMenuItem,
            stopBackupBottomSheetMenuItem: StopBackupBottomSheetMenuItem,
            removeBackupFolderBottomSheetMenuItem: RemoveBackupFolderBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                editMenuAction,
                moveMenuAction,
                hideMenuAction,
                unhideMenuAction,
                shareFolderMenuAction,
                slideshowMenuAction,
                syncBottomSheetMenuItem,
                addToBottomSheetMenuItem,
                addToAlbumBottomSheetMenuItem,
                pauseSyncBottomSheetMenuItem,
                resumeSyncBottomSheetMenuItem,
                pauseBackupBottomSheetMenuItem,
                resumeBackupBottomSheetMenuItem,
                stopSyncBottomSheetMenuItem,
                stopBackupBottomSheetMenuItem,
                removeBackupFolderBottomSheetMenuItem,
            )
        }

        /**
         * Provide outgoing shares toolbar options
         */
        @Provides
        @ElementsIntoSet
        @OutgoingShares
        @Singleton
        fun provideOutgoingSharesBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            editMenuAction: EditBottomSheetMenuItem,
            shareFolderMenuAction: ShareFolderBottomSheetMenuItem,
            slideshowMenuAction: SlideshowBottomSheetMenuItem,
            addToBottomSheetMenuItem: AddToBottomSheetMenuItem,
            addToAlbumBottomSheetMenuItem: AddToAlbumBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                editMenuAction,
                shareFolderMenuAction,
                slideshowMenuAction,
                addToBottomSheetMenuItem,
                addToAlbumBottomSheetMenuItem,
            )
        }

        /**
         * Provide incoming shares toolbar options
         */
        @Provides
        @ElementsIntoSet
        @IncomingShares
        @Singleton
        fun provideIncomingSharesBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            editMenuAction: EditBottomSheetMenuItem,
            moveMenuAction: MoveBottomSheetMenuItem,
            shareFolderMenuAction: ShareFolderBottomSheetMenuItem,
            slideshowMenuAction: SlideshowBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                editMenuAction,
                moveMenuAction,
                shareFolderMenuAction,
                slideshowMenuAction,
            )
        }

        /**
         * Provide links bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @Links
        @Singleton
        fun provideLinkSharesBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            editMenuAction: EditBottomSheetMenuItem,
            shareFolderMenuAction: ShareFolderBottomSheetMenuItem,
            slideshowMenuAction: SlideshowBottomSheetMenuItem,
            addToBottomSheetMenuItem: AddToBottomSheetMenuItem,
            addToAlbumBottomSheetMenuItem: AddToAlbumBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                editMenuAction,
                shareFolderMenuAction,
                slideshowMenuAction,
                addToBottomSheetMenuItem,
                addToAlbumBottomSheetMenuItem,
            )
        }

        /**
         * Provide rubbish bin bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @RubbishBin
        @Singleton
        fun provideRubbishBinsBottomSheetOptions(
            deletePermanentlyMenuAction: DeletePermanentlyBottomSheetMenuItem,
            infoMenuAction: InfoBottomSheetMenuItem,
            restoreMenuAction: RestoreBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return setOf(
                deletePermanentlyMenuAction,
                infoMenuAction,
                restoreMenuAction,
            )
        }

        /**
         * Provide backups bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @Backups
        @Singleton
        fun provideBackupsBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            editMenuAction: EditBottomSheetMenuItem,
            moveMenuAction: MoveBottomSheetMenuItem,
            hideMenuAction: HideBottomSheetMenuItem,
            unhideMenuAction: UnhideBottomSheetMenuItem,
            shareFolderMenuAction: ShareFolderBottomSheetMenuItem,
            slideshowMenuAction: SlideshowBottomSheetMenuItem,
            pauseBackupBottomSheetMenuItem: PauseBackupBottomSheetMenuItem,
            resumeBackupBottomSheetMenuItem: ResumeBackupBottomSheetMenuItem,
            stopBackupBottomSheetMenuItem: StopBackupBottomSheetMenuItem,
            removeBackupFolderBottomSheetMenuItem: RemoveBackupFolderBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                editMenuAction,
                moveMenuAction,
                hideMenuAction,
                unhideMenuAction,
                shareFolderMenuAction,
                slideshowMenuAction,
                pauseBackupBottomSheetMenuItem,
                resumeBackupBottomSheetMenuItem,
                stopBackupBottomSheetMenuItem,
                removeBackupFolderBottomSheetMenuItem,
            )
        }

        /**
         * Provide videos bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @Videos
        @Singleton
        fun provideVideosBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            editMenuAction: EditBottomSheetMenuItem,
            moveMenuAction: MoveBottomSheetMenuItem,
            hideMenuAction: HideBottomSheetMenuItem,
            unhideMenuAction: UnhideBottomSheetMenuItem,
            shareFolderMenuAction: ShareFolderBottomSheetMenuItem,
            slideshowMenuAction: SlideshowBottomSheetMenuItem,
            addToPlaylistBottomSheetMenuItem: AddToPlaylistBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                editMenuAction,
                moveMenuAction,
                hideMenuAction,
                unhideMenuAction,
                shareFolderMenuAction,
                slideshowMenuAction,
                addToPlaylistBottomSheetMenuItem,
            )
        }

        /**
         * Provide video playlists toolbar options
         */
        @Provides
        @ElementsIntoSet
        @VideoPlaylist
        @Singleton
        fun provideVideoPlaylistsBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            moveMenuAction: MoveBottomSheetMenuItem,
            hideMenuAction: HideBottomSheetMenuItem,
            unhideMenuAction: UnhideBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                moveMenuAction,
                hideMenuAction,
                unhideMenuAction,
            )
        }

        /**
         * Provide VideoRecentlyWatched toolbar options
         */
        @Provides
        @ElementsIntoSet
        @VideoRecentlyWatched
        @Singleton
        fun provideVideoRecentlyWatchedBottomSheetOptions(
            @BaseShareMenuItems baseItems: Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>,
            moveMenuAction: MoveBottomSheetMenuItem,
            hideMenuAction: HideBottomSheetMenuItem,
            unhideMenuAction: UnhideBottomSheetMenuItem,
            removeRecentlyWatchedVideoAction: RemoveRecentlyWatchedVideoBottomSheetItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return baseItems + setOf(
                moveMenuAction,
                hideMenuAction,
                unhideMenuAction,
                removeRecentlyWatchedVideoAction,
            )
        }

        /**
         * Provide folder link toolbar options
         */
        @Provides
        @ElementsIntoSet
        @FolderLink
        @Singleton
        fun provideFolderLinkOptions(
            saveToMegaBottomSheetMenuItem: SaveToMegaBottomSheetMenuItem,
            downloadMenuAction: DownloadBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return setOf(
                saveToMegaBottomSheetMenuItem,
                downloadMenuAction,
            )
        }

        /**
         * Provide file link toolbar options
         */
        @Provides
        @ElementsIntoSet
        @FileLink
        @Singleton
        fun provideFileLinkOptions(
            saveToMegaBottomSheetMenuItem: SaveToMegaBottomSheetMenuItem,
            downloadMenuAction: DownloadBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return setOf(
                saveToMegaBottomSheetMenuItem,
                downloadMenuAction,
            )
        }

        /**
         * Provide video player default bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @MediaPlayerDefault
        @Singleton
        fun provideVideoPlayerDefaultBottomSheetOptions(
            infoMenuAction: InfoBottomSheetMenuItem,
            downloadMenuAction: DownloadBottomSheetMenuItem,
            sendToChatMenuAction: SendToChatBottomSheetMenuItem,
            copyMenuAction: CopyBottomSheetMenuItem,
            shareMenuAction: ShareBottomSheetMenuItem,
            manageLinkMenuAction: ManageLinkBottomSheetMenuItem,
            getLinkMenuAction: GetLinkBottomSheetMenuItem,
            removeLinkMenuAction: RemoveLinkBottomSheetMenuItem,
            hideMenuAction: HideBottomSheetMenuItem,
            unhideMenuAction: UnhideBottomSheetMenuItem,
            renameMenuAction: RenameBottomSheetMenuItem,
            moveMenuAction: MoveBottomSheetMenuItem,
            trashMenuAction: TrashBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return setOf(
                infoMenuAction,
                downloadMenuAction,
                sendToChatMenuAction,
                copyMenuAction,
                shareMenuAction,
                manageLinkMenuAction,
                getLinkMenuAction,
                removeLinkMenuAction,
                hideMenuAction,
                unhideMenuAction,
                renameMenuAction,
                moveMenuAction,
                trashMenuAction,
            )
        }

        /**
         * Provide video player versions bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @MediaPlayerVersions
        @Singleton
        fun provideVideoPlayerVersionsBottomSheetOptions(
            downloadMenuAction: DownloadBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> = setOf(downloadMenuAction)

        /**
         * Provide bottom sheet options for a node opened from the version list
         */
        @Provides
        @ElementsIntoSet
        @Versions
        @Singleton
        fun provideVersionsBottomSheetOptions(
            downloadMenuAction: DownloadBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> = setOf(downloadMenuAction)

        /**
         * Provide video player image viewer bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @MediaPlayerImageViewer
        @Singleton
        fun provideVideoPlayerImageViewerBottomSheetOptions(
            downloadMenuAction: DownloadBottomSheetMenuItem,
            hideMenuAction: HideBottomSheetMenuItem,
            unhideMenuAction: UnhideBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> = setOf(
            downloadMenuAction,
            hideMenuAction,
            unhideMenuAction,
        )

        /**
         * Provide video player zip file bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @MediaPlayerZipFile
        @Singleton
        fun provideVideoPlayerZipFileOptions(
            downloadMenuAction: DownloadBottomSheetMenuItem,
            shareMenuAction: ZipFileShareBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> = setOf(
            downloadMenuAction,
            shareMenuAction,
        )

        /**
         * Provide offline bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @Offline
        @Singleton
        fun provideOfflineBottomSheetOptions(
            infoMenuAction: InfoBottomSheetMenuItem,
            openWithMenuAction: OpenWithBottomSheetMenuItem,
            shareMenuAction: OfflineShareBottomSheetMenuItem,
            downloadMenuAction: DownloadBottomSheetMenuItem,
            removeOfflineMenuAction: RemoveAvailableOfflineBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return setOf(
                infoMenuAction,
                openWithMenuAction,
                shareMenuAction,
                downloadMenuAction,
                removeOfflineMenuAction,
            )
        }

        /**
         * Provide chat bottom sheet options
         */
        @Provides
        @ElementsIntoSet
        @Chat
        @Singleton
        fun provideChatBottomSheetOptions(
            infoMenuAction: InfoBottomSheetMenuItem,
            downloadMenuAction: DownloadBottomSheetMenuItem,
            availableOfflineMenuAction: AvailableOfflineBottomSheetMenuItem,
            removeOfflineMenuAction: RemoveAvailableOfflineBottomSheetMenuItem,
            saveToMegaBottomSheetMenuItem: SaveToMegaBottomSheetMenuItem,
        ): Set<NodeBottomSheetMenuItem<MenuActionWithIcon>> {
            return setOf(
                infoMenuAction,
                downloadMenuAction,
                availableOfflineMenuAction,
                removeOfflineMenuAction,
                saveToMegaBottomSheetMenuItem
            )
        }
    }
}
