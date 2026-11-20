package mega.privacy.android.feature.mediaplayer.videoplayer.presentation.mapper

import mega.privacy.android.domain.usecase.GetParentNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodeByHandleUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByIdUseCase
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSource
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoPlayerLaunchSourceType
import mega.privacy.android.feature.mediaplayer.videoplayer.presentation.model.VideoQueueTitle
import mega.privacy.android.shared.resources.R as sharedR
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import java.io.File
import javax.inject.Inject

/**
 * Works out the title of the play queue from where the video was opened, as the live player does.
 *
 * Returns null when the launch has no queue, or when the section has no shared string yet. That
 * is the Backups root and the root of the files a contact shared.
 */
internal class VideoQueueTitleMapper @Inject constructor(
    private val getVideoNodeByHandleUseCase: GetVideoNodeByHandleUseCase,
    private val getOfflineNodeInformationByIdUseCase: GetOfflineNodeInformationByIdUseCase,
    private val getRootNodeFromMegaApiFolderUseCase: GetRootNodeFromMegaApiFolderUseCase,
    private val getParentNodeFromMegaApiFolderUseCase: GetParentNodeFromMegaApiFolderUseCase,
) {

    suspend operator fun invoke(source: VideoPlayerLaunchSource): VideoQueueTitle? {
        if (!source.isPlaylist || !source.rebuildPlaylist) return null
        val isRoot = source.parentHandle == INVALID_HANDLE
        return when (source.sourceType) {
            VideoPlayerLaunchSourceType.Offline ->
                if (source.parentId == NO_OFFLINE_PARENT) {
                    VideoQueueTitle.Resource(sharedR.string.section_saved_for_offline_new)
                } else {
                    text(getOfflineNodeInformationByIdUseCase(source.parentId)?.name)
                }

            VideoPlayerLaunchSourceType.Zip -> {
                val folder = source.offlinePathDirectory
                    ?: source.localFilePath?.let { File(it).parent }
                // The live player names the queue after the folder above the one that is played.
                text(folder?.let { File(it).parentFile?.name })
            }

            VideoPlayerLaunchSourceType.VideoBrowse ->
                VideoQueueTitle.Resource(sharedR.string.media_videos_tab_title)

            VideoPlayerLaunchSourceType.Recents,
            VideoPlayerLaunchSourceType.RecentsBucket,
                -> VideoQueueTitle.Resource(sharedR.string.section_recents)

            VideoPlayerLaunchSourceType.FolderLink -> text(
                if (isRoot) {
                    getRootNodeFromMegaApiFolderUseCase()
                } else {
                    getParentNodeFromMegaApiFolderUseCase(source.parentHandle)
                }?.name
            )

            VideoPlayerLaunchSourceType.Search -> text(source.mediaQueueTitle)

            VideoPlayerLaunchSourceType.ImageViewer if source.searchedItems != null ->
                text(source.mediaQueueTitle)

            VideoPlayerLaunchSourceType.Links if isRoot ->
                VideoQueueTitle.Resource(sharedR.string.shares_screen_links_shares_tab_title)

            VideoPlayerLaunchSourceType.IncomingShares if isRoot ->
                VideoQueueTitle.Resource(sharedR.string.shares_screen_incoming_shares_tab_title)

            VideoPlayerLaunchSourceType.OutgoingShares if isRoot ->
                VideoQueueTitle.Resource(sharedR.string.shares_screen_outgoing_shares_tab_title)

            VideoPlayerLaunchSourceType.RubbishBin if isRoot ->
                VideoQueueTitle.Resource(sharedR.string.general_section_rubbish_bin)

            VideoPlayerLaunchSourceType.Backups if isRoot -> null
            VideoPlayerLaunchSourceType.ContactFile if isRoot -> null

            VideoPlayerLaunchSourceType.FileBrowser,
            VideoPlayerLaunchSourceType.RubbishBin,
            VideoPlayerLaunchSourceType.Backups,
            VideoPlayerLaunchSourceType.Links,
            VideoPlayerLaunchSourceType.IncomingShares,
            VideoPlayerLaunchSourceType.OutgoingShares,
            VideoPlayerLaunchSourceType.ContactFile,
            VideoPlayerLaunchSourceType.MediaDiscovery,
            VideoPlayerLaunchSourceType.ImageViewer,
            VideoPlayerLaunchSourceType.AlbumSharing,
            VideoPlayerLaunchSourceType.Favourites,
                -> if (isRoot) {
                VideoQueueTitle.Resource(sharedR.string.general_section_cloud_drive)
            } else {
                text(getVideoNodeByHandleUseCase(source.parentHandle)?.name)
            }

            VideoPlayerLaunchSourceType.FileLink,
            VideoPlayerLaunchSourceType.Chat,
            VideoPlayerLaunchSourceType.Versions,
            VideoPlayerLaunchSourceType.External,
            VideoPlayerLaunchSourceType.Invalid,
            VideoPlayerLaunchSourceType.Unknown,
                -> null
        }
    }

    private fun text(value: String?): VideoQueueTitle? =
        value?.takeIf { it.isNotEmpty() }?.let { VideoQueueTitle.Text(it) }
}

private const val NO_OFFLINE_PARENT = -1
