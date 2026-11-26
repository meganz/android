package mega.privacy.android.app.presentation.videoplayer

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.Surface
import android.view.TextureView
import android.view.View
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import mega.privacy.android.analytics.Analytics
import mega.privacy.android.app.R
import mega.privacy.android.app.appstate.global.quota.TransferOverQuotaEventQueue
import mega.privacy.android.app.appstate.global.quota.TransferOverQuotaSource
import mega.privacy.android.app.di.mediaplayer.VideoPlayer
import mega.privacy.android.app.mediaplayer.gateway.MediaPlayerGateway
import mega.privacy.android.app.mediaplayer.isStreamingOverQuotaError
import mega.privacy.android.app.mediaplayer.model.MediaPlaySources
import mega.privacy.android.app.mediaplayer.model.SpeedPlaybackItem
import mega.privacy.android.app.mediaplayer.service.Metadata
import mega.privacy.android.app.presentation.videoplayer.mapper.PlayerErrorTypeMapper
import mega.privacy.android.app.presentation.videoplayer.mapper.VideoPlayerItemMapper
import mega.privacy.android.app.presentation.videoplayer.model.MediaPlaybackState
import mega.privacy.android.app.presentation.videoplayer.model.PlayerErrorType
import mega.privacy.android.app.presentation.videoplayer.model.SubtitleSelectedStatus
import mega.privacy.android.app.presentation.videoplayer.model.VideoPlayerItem
import mega.privacy.android.app.presentation.videoplayer.model.VideoPlayerUiState
import mega.privacy.android.app.presentation.videoplayer.model.VideoSize
import mega.privacy.android.app.utils.Constants
import mega.privacy.android.app.utils.Constants.CONTACT_FILE_ADAPTER
import mega.privacy.android.app.utils.Constants.FOLDER_LINK_ADAPTER
import mega.privacy.android.app.utils.Constants.FROM_ALBUM_SHARING
import mega.privacy.android.app.utils.Constants.FROM_CHAT
import mega.privacy.android.app.utils.Constants.FROM_IMAGE_VIEWER
import mega.privacy.android.app.utils.Constants.FROM_MEDIA_DISCOVERY
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_ADAPTER_TYPE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_FILE_NAME
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_HANDLE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_HANDLES_NODES_SEARCH
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_IS_PLAYLIST
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_MEDIA_QUEUE_TITLE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_OFFLINE_PATH_DIRECTORY
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_ORDER_GET_CHILDREN
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_PARENT_ID
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_PARENT_NODE_HANDLE
import mega.privacy.android.app.utils.Constants.INTENT_EXTRA_KEY_REBUILD_PLAYLIST
import mega.privacy.android.app.utils.Constants.INVALID_SIZE
import mega.privacy.android.app.utils.Constants.INVALID_VALUE
import mega.privacy.android.app.utils.Constants.NODE_HANDLES
import mega.privacy.android.app.utils.Constants.OFFLINE_ADAPTER
import mega.privacy.android.app.utils.Constants.RECENTS_ADAPTER
import mega.privacy.android.app.utils.Constants.RECENTS_BUCKET_ADAPTER
import mega.privacy.android.app.utils.Constants.SEARCH_BY_ADAPTER
import mega.privacy.android.app.utils.Constants.VERSIONS_ADAPTER
import mega.privacy.android.app.utils.Constants.VIDEO_BROWSE_ADAPTER
import mega.privacy.android.app.utils.Constants.ZIP_ADAPTER
import mega.privacy.android.app.utils.FileUtil
import mega.privacy.android.core.formatter.mapper.DurationInSecondsTextMapper
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.account.business.BusinessAccountStatus
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.entity.mediaplayer.RepeatToggleMode
import mega.privacy.android.domain.entity.mediaplayer.SubtitleFileInfo
import mega.privacy.android.domain.entity.node.FileNode
import mega.privacy.android.domain.entity.node.NodeChanges
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.entity.transfer.TransferEvent
import mega.privacy.android.domain.exception.BlockedMegaException
import mega.privacy.android.domain.exception.QuotaExceededMegaException
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.qualifier.MainDispatcher
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetFileTypeInfoByNameUseCase
import mega.privacy.android.domain.usecase.GetLocalFilePathUseCase
import mega.privacy.android.domain.usecase.GetLocalLinkFromMegaApiUseCase
import mega.privacy.android.domain.usecase.GetOfflineNodesByParentIdUseCase
import mega.privacy.android.domain.usecase.GetParentNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.GetRubbishNodeUseCase
import mega.privacy.android.domain.usecase.GetUserNameByEmailUseCase
import mega.privacy.android.domain.usecase.IsHiddenNodesOnboardedUseCase
import mega.privacy.android.domain.usecase.MonitorPlaybackTimesUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.call.IsParticipatingInChatCallUseCase
import mega.privacy.android.domain.usecase.continuewhereleftoff.SaveRecentlyUsedMediaItemIfQualifiesUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.file.GetFileByPathUseCase
import mega.privacy.android.domain.usecase.file.GetFingerprintUseCase
import mega.privacy.android.domain.usecase.login.IsUserLoggedInUseCase
import mega.privacy.android.domain.usecase.mediaplayer.GetLocalFolderLinkUseCase
import mega.privacy.android.domain.usecase.mediaplayer.GetMediaPlaybackInfoUseCase
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerIsRunningUseCase
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStartUseCase
import mega.privacy.android.domain.usecase.mediaplayer.HttpServerStopUseCase
import mega.privacy.android.domain.usecase.mediaplayer.PlayedPastThresholdTracker
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetSRTSubtitleFileListUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetSubtitleFileLocalLinkUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodeByHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesByEmailUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesByHandlesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesByParentHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesFromInSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesFromOutSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesFromPublicLinksUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideoNodesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideosByParentHandleFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.GetVideosBySearchTypeUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.MonitorVideoRepeatModeUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.MonitorVideoShuffleEnabledUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.SavePlaybackTimesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.SaveVideoPlaybackInfoUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.SetVideoRepeatModeUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.SetVideoShuffleEnabledUseCase
import mega.privacy.android.domain.usecase.mediaplayer.videoplayer.TrackPlaybackPositionUseCase
import mega.privacy.android.domain.usecase.network.MonitorConnectivityUseCase
import mega.privacy.android.domain.usecase.node.CheckNodeAccessibilityUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInBackupsUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInCloudDriveUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishBinUseCase
import mega.privacy.android.domain.usecase.node.IsNodeInRubbishOrDeletedUseCase
import mega.privacy.android.domain.usecase.node.MonitorNodeUpdatesUseCase
import mega.privacy.android.domain.usecase.node.backup.GetBackupsNodeUseCase
import mega.privacy.android.domain.usecase.offline.GetOfflineNodeInformationByIdUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.setting.MonitorSubFolderMediaDiscoverySettingsUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetPreviewUseCase
import mega.privacy.android.domain.usecase.thumbnailpreview.GetThumbnailUseCase
import mega.privacy.android.domain.usecase.transfers.MonitorTransferEventsUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.GetDownloadLocationOrDefaultUseCase
import mega.privacy.android.domain.usecase.transfers.overquota.BroadcastTransferOverQuotaUseCase
import mega.privacy.android.domain.usecase.transfers.overquota.IsInTransferOverQuotaUseCase
import mega.privacy.android.domain.usecase.transfers.overquota.MonitorTransferOverQuotaUseCase
import mega.privacy.android.domain.usecase.videosection.SaveVideoRecentlyWatchedUseCase
import mega.privacy.android.feature.mediaplayer.data.mapper.MediaCacheKeyMapper
import mega.privacy.android.feature.mediaplayer.presentation.model.MediaQueueItemType
import mega.privacy.android.legacy.core.ui.model.SearchWidgetState
import mega.privacy.android.navigation.ExtraConstant.INTENT_EXTRA_KEY_NEED_STOP_HTTP_SERVER
import mega.privacy.android.navigation.PendingFileLinkPreviewAutoOpen
import mega.privacy.android.navigation.contract.queue.snackbar.SnackbarEventQueue
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.BACKUPS_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.FAVOURITES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.FILE_BROWSER_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.FILE_LINK_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.INCOMING_SHARES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.LINKS_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.RUBBISH_BIN_ADAPTER
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.mobile.analytics.event.LockButtonPressedEvent
import mega.privacy.mobile.analytics.event.OffOptionForHideSubtitlePressedEvent
import mega.privacy.mobile.analytics.event.UnlockButtonPressedEvent
import mega.privacy.mobile.analytics.event.VideoPlaybackAviStartedEvent
import mega.privacy.mobile.analytics.event.VideoPlaybackMkvStartedEvent
import mega.privacy.mobile.analytics.event.VideoPlaybackMovStartedEvent
import mega.privacy.mobile.analytics.event.VideoPlaybackMp4StartedEvent
import mega.privacy.mobile.analytics.event.VideoPlaybackOtherStartedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerIsActivatedEvent
import mega.privacy.mobile.analytics.event.VideoPlayerOpenedWithShuffleOnEvent
import mega.privacy.mobile.analytics.event.VideoPlayerShuffleDisabledEvent
import mega.privacy.mobile.analytics.event.VideoPlayerShuffleEnabledEvent
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import timber.log.Timber
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Collections
import java.util.Date
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * ViewModel for video player.
 */
@HiltViewModel(assistedFactory = VideoPlayerViewModelV2.Factory::class)
class VideoPlayerViewModelV2 @AssistedInject constructor(
    @ApplicationContext private val context: Context,
    @VideoPlayer private val mediaPlayerGateway: MediaPlayerGateway,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val videoPlayerItemMapper: VideoPlayerItemMapper,
    private val getVideoNodeByHandleUseCase: GetVideoNodeByHandleUseCase,
    private val getVideoNodesUseCase: GetVideoNodesUseCase,
    private val getVideoNodesFromPublicLinksUseCase: GetVideoNodesFromPublicLinksUseCase,
    private val getVideoNodesFromInSharesUseCase: GetVideoNodesFromInSharesUseCase,
    private val getVideoNodesFromOutSharesUseCase: GetVideoNodesFromOutSharesUseCase,
    private val getVideoNodesByEmailUseCase: GetVideoNodesByEmailUseCase,
    private val getUserNameByEmailUseCase: GetUserNameByEmailUseCase,
    private val getRubbishNodeUseCase: GetRubbishNodeUseCase,
    private val getBackupsNodeUseCase: GetBackupsNodeUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val getVideosBySearchTypeUseCase: GetVideosBySearchTypeUseCase,
    private val getVideoNodesByParentHandleUseCase: GetVideoNodesByParentHandleUseCase,
    private val getVideoNodesByHandlesUseCase: GetVideoNodesByHandlesUseCase,
    private val getRootNodeFromMegaApiFolderUseCase: GetRootNodeFromMegaApiFolderUseCase,
    private val getParentNodeFromMegaApiFolderUseCase: GetParentNodeFromMegaApiFolderUseCase,
    private val getVideosByParentHandleFromMegaApiFolderUseCase: GetVideosByParentHandleFromMegaApiFolderUseCase,
    private val monitorSubFolderMediaDiscoverySettingsUseCase: MonitorSubFolderMediaDiscoverySettingsUseCase,
    private val getThumbnailUseCase: GetThumbnailUseCase,
    private val getPreviewUseCase: GetPreviewUseCase,
    private val httpServerIsRunningUseCase: HttpServerIsRunningUseCase,
    private val httpServerStartUseCase: HttpServerStartUseCase,
    private val httpServerStopUseCase: HttpServerStopUseCase,
    private val getLocalFolderLinkUseCase: GetLocalFolderLinkUseCase,
    private val getFileTypeInfoByNameUseCase: GetFileTypeInfoByNameUseCase,
    private val getOfflineNodeInformationByIdUseCase: GetOfflineNodeInformationByIdUseCase,
    private val getOfflineNodesByParentIdUseCase: GetOfflineNodesByParentIdUseCase,
    private val getLocalLinkFromMegaApiUseCase: GetLocalLinkFromMegaApiUseCase,
    private val getLocalFilePathUseCase: GetLocalFilePathUseCase,
    private val getFingerprintUseCase: GetFingerprintUseCase,
    private val monitorTransferEventsUseCase: MonitorTransferEventsUseCase,
    private val getFileByPathUseCase: GetFileByPathUseCase,
    private val monitorVideoRepeatModeUseCase: MonitorVideoRepeatModeUseCase,
    private val monitorVideoShuffleEnabledUseCase: MonitorVideoShuffleEnabledUseCase,
    private val saveVideoRecentlyWatchedUseCase: SaveVideoRecentlyWatchedUseCase,
    private val saveRecentlyUsedMediaItemIfQualifiesUseCase: SaveRecentlyUsedMediaItemIfQualifiesUseCase,
    private val setVideoRepeatModeUseCase: SetVideoRepeatModeUseCase,
    private val setVideoShuffleEnabledUseCase: SetVideoShuffleEnabledUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val isHiddenNodesOnboardedUseCase: IsHiddenNodesOnboardedUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val isNodeInRubbishBinUseCase: IsNodeInRubbishBinUseCase,
    private val isNodeInBackupsNodeUseCase: IsNodeInBackupsUseCase,
    private val isNodeInCloudDriveUseCase: IsNodeInCloudDriveUseCase,
    private val monitorNodeUpdatesUseCase: MonitorNodeUpdatesUseCase,
    private val checkNodeAccessibilityUseCase: CheckNodeAccessibilityUseCase,
    private val durationInSecondsTextMapper: DurationInSecondsTextMapper,
    private val isParticipatingInChatCallUseCase: IsParticipatingInChatCallUseCase,
    private val trackPlaybackPositionUseCase: TrackPlaybackPositionUseCase,
    private val saveVideoPlaybackInfoUseCase: SaveVideoPlaybackInfoUseCase,
    private val monitorPlaybackTimesUseCase: MonitorPlaybackTimesUseCase,
    private val savePlaybackTimesUseCase: SavePlaybackTimesUseCase,
    private val getSRTSubtitleFileListUseCase: GetSRTSubtitleFileListUseCase,
    private val getSubtitleFileLocalLinkUseCase: GetSubtitleFileLocalLinkUseCase,
    private val broadcastTransferOverQuotaUseCase: BroadcastTransferOverQuotaUseCase,
    private val monitorTransferOverQuotaUseCase: MonitorTransferOverQuotaUseCase,
    private val isInTransferOverQuotaUseCase: IsInTransferOverQuotaUseCase,
    private val transferOverQuotaEventQueue: TransferOverQuotaEventQueue,
    private val monitorConnectivityUseCase: MonitorConnectivityUseCase,
    private val playerErrorTypeMapper: PlayerErrorTypeMapper,
    @Assisted private val args: Args,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
    private val getMediaPlaybackInfoUseCase: GetMediaPlaybackInfoUseCase,
    private val isUserLoggedInUseCase: IsUserLoggedInUseCase,
    private val pendingFileLinkPreviewAutoOpen: PendingFileLinkPreviewAutoOpen,
    private val isNodeInRubbishOrDeletedUseCase: IsNodeInRubbishOrDeletedUseCase,
    private val snackbarEventQueue: SnackbarEventQueue,
    private val getDownloadLocationOrDefaultUseCase: GetDownloadLocationOrDefaultUseCase,
    private val mediaCacheKeyMapper: MediaCacheKeyMapper,
) : ViewModel() {

    val uiState: StateFlow<VideoPlayerUiState>
        field: MutableStateFlow<VideoPlayerUiState> = MutableStateFlow(
            VideoPlayerUiState(
                fileLinkUrl = args.fileLinkUrl,
                localFilePath = args.localFilePath,
                serializedData = args.serializedData,
                chatId = args.chatId,
                msgId = args.msgId,
            )
        )

    /**
     * Arm the file link preview to auto-open once the link reloads after a logged-out
     * "Save to MEGA" sign in, so the user lands back on this video.
     */
    fun armPendingPreviewAutoOpen() {
        pendingFileLinkPreviewAutoOpen.arm()
    }

    private var needStopStreamingServer = false
    private var playerRetry = 0

    /**
     * The last snapshot handed to an immediate save. Leaving the player while paused fires more
     * than one save point for the same position, and each one rewrites the whole DataStore map,
     * so an unchanged snapshot is skipped. Only touched from the main thread, where every save
     * point is invoked.
     */
    private var lastSavedPlaybackInfo: MediaPlaybackInfo? = null

    /**
     * The last snapshot taken of the playing item, whether or not it was saved. Kept so the item
     * being left on a track change can be saved with its own duration, which the player already
     * reports as the next item duration by the time that callback arrives.
     *
     * Written from the periodic tracker as well as from every immediate save, and read without
     * synchronisation: both rely on the tracker collecting on the main thread. Giving the ticker
     * its own dispatcher would make this a data race.
     */
    private var lastTrackedPlaybackInfo: MediaPlaybackInfo? = null

    private val playedPastThresholdTracker = PlayedPastThresholdTracker()

    private var searchQuery: String = ""
    private val mediaItemsDuringChanged = mutableListOf<MediaItem>()
    private var searchJob: Job? = null
    private val mutex = Mutex()
    private var playbackPositionJob: Job? = null
    private var posterLoadJob: Job? = null
    private var playbackSourcesJob: Job? = null
    private var saveShuffleJob: Job? = null
    private var isTimelineListenerAdded = false

    /**
     * The player draws a new shuffle order every time its media items change, so the queue is
     * put back in playback order from the player itself rather than from whichever call site
     * rebuilt it.
     */
    internal val timelineListener = object : Player.Listener {
        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            // A source update carries no new order; only a playlist change draws one.
            if (reason != Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) return
            if (!uiState.value.isShuffleEnabled) return
            // A setting restored before the player held a queue has nothing to shuffle, and a
            // player created to replace another starts with shuffle off however long the
            // setting has been on.
            if (mediaPlayerGateway.isShuffleEnabled()) refreshQueueToPlaybackOrder()
            else applyShuffleToPlayer(enabled = true)
        }
    }

    // Resolving a node's local path goes through MediaStore, and each query leaves an observer
    // registered inside MediaProvider until its cursor is released. The system kills a provider
    // that accumulates too many, so this caps how many of those are in flight at once. The rest
    // of the per-node work stays at BUILD_PLAYBACK_SOURCES_CONCURRENCY.
    private val localPathLookups = Semaphore(LOCAL_PATH_LOOKUP_CONCURRENCY)
    private var hasCheckedPlaybackPosition = false
    private var currentIntent: Intent? = null

    private var isPausedByUser = false
    private var allowUpdatePausedByUser = true
    private var wasPlayingBeforeSubtitleDialog = false
    private var isTransferOverQuota = false

    /**
     * Cached at construction so the resume check does not have to resolve the flag on the launch
     * path. A launch that beats this read falls back to DataStore, which is written on every tick
     * and therefore holds the same position.
     */
    private var isPlaybackFromDatabaseEnabled = false

    init {
        uiState.update {
            it.copy(
                nodeSourceType = adapterTypeToNodeSourceType(),
                isAlbumSharingLink = args.adapterType == FROM_ALBUM_SHARING,
            )
        }
        setupTransferListener()

        handleHiddenNodesUIFlow()
        monitorIsHiddenNodesOnboarded()

        updateNameWhenNodeUpdates()
        observeDiscardedPlayingNode()
        monitorConnectivity()
        monitorTransferOverQuota()
        loadPipFeatureFlag()
        loadPlaybackSourceFeatureFlag()
        loadShuffleFeatureFlag()
        loadLinkAndLoginState()
    }

    /**
     * Streaming over quota keeps the SDK raising the event for every streaming request, so the
     * player is stopped instead of retried. Leaving it idle means nothing re-requests the stream
     * until the user asks for it, which is what stops the warning from reappearing as soon as it
     * is dismissed.
     *
     * The monitor is backed by a state flow that replays the current value on subscription, and
     * that value is never reset while logged in, so the initial emission is skipped: a session
     * started after an earlier quota hit (e.g. playing a local file, or streaming after the window
     * expired) must not start paused. Quota hits during this session still arrive as new
     * emissions, and streaming inside an active window is caught by the quota check in
     * onPlayerError.
     */
    private fun monitorTransferOverQuota() {
        monitorTransferOverQuotaUseCase()
            .drop(1)
            .onEach { isOverQuota ->
                if (isOverQuota) {
                    enterOverQuotaPausedState()
                } else {
                    clearOverQuotaState()
                }
            }
            .catch { Timber.e(it) }
            .launchIn(viewModelScope)
    }

    private fun clearOverQuotaState() {
        isTransferOverQuota = false
        playerRetry = 0
        uiState.update {
            it.copy(
                isStreamingPausedForOverQuota = false,
                overQuotaPosterPath = null,
            )
        }
    }

    /**
     * Leaves playback paused for the over-quota window instead of retrying — retries can never
     * succeed and only keep the loading indicator spinning — and loads the node preview as a
     * poster so the user sees the video content instead of a black surface.
     */
    private fun enterOverQuotaPausedState() {
        isTransferOverQuota = true
        pausePlaybackNonUserInitiated()
        uiState.update { it.copy(isStreamingPausedForOverQuota = true) }
        loadOverQuotaPoster()
    }

    private fun loadOverQuotaPoster() {
        if (uiState.value.overQuotaPosterPath != null) return
        val handle = uiState.value.currentPlayingHandle
        posterLoadJob?.cancel()
        posterLoadJob = viewModelScope.launch {
            val poster = runCatching {
                getVideoNodeByHandleUseCase(handle)?.let { getPreviewUseCase(it) }
            }.onFailure { Timber.e(it, "Failed to load over-quota preview") }.getOrNull()
                ?: runCatching { getThumbnailUseCase(handle) }
                    .onFailure { Timber.e(it, "Failed to load over-quota thumbnail") }
                    .getOrNull()
            poster?.let { file ->
                uiState.update {
                    // Two loads can be in flight across a track change; only the one for the
                    // still-current item may win.
                    if (it.currentPlayingHandle == handle) {
                        it.copy(overQuotaPosterPath = file.absolutePath)
                    } else {
                        it
                    }
                }
            }
        }
    }

    private fun loadLinkAndLoginState() {
        viewModelScope.launch {
            val isFromLink = args.adapterType == FILE_LINK_ADAPTER
                    || args.adapterType == FOLDER_LINK_ADAPTER
                    || args.adapterType == FROM_ALBUM_SHARING
            val isLoggedIn = runCatching { isUserLoggedInUseCase() }.getOrDefault(false)
            val isFromOffline = args.adapterType == OFFLINE_ADAPTER
            uiState.update {
                it.copy(
                    isFromLink = isFromLink,
                    isLoggedIn = isLoggedIn,
                    isFromOffline = isFromOffline,
                )
            }
        }
    }

    private fun loadPlaybackSourceFeatureFlag() {
        viewModelScope.launch {
            runCatching {
                isPlaybackFromDatabaseEnabled =
                    getFeatureFlagValueUseCase(ApiFeatures.VideoPlaybackFromDatabase)
            }.onFailure {
                Timber.e(it, "Failed to load VideoPlaybackFromDatabase feature flag")
            }
        }
    }

    private fun loadPipFeatureFlag() {
        viewModelScope.launch {
            runCatching {
                val enabled = getFeatureFlagValueUseCase(ApiFeatures.VideoPlayerPictureInPicture)
                uiState.update { it.copy(isPipEnabled = enabled) }
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    /**
     * Flips shuffle on or off.
     *
     * The current value is read inside the update so the flip cannot race the restore in
     * [restoreShuffleEnabled], which writes the same field. The caller is a Compose click handler,
     * whose view of the state lags the flow by a frame, so its own copy must not be used here.
     *
     * Saves on [applicationScope], not on the view model scope, because leaving the player right
     * after the tap would cancel the write and lose the setting this ticket exists to keep.
     * That scope runs on the default dispatcher, so each save waits for the previous one to
     * finish; otherwise two quick taps could reach the preference in the opposite order and
     * leave it disagreeing with the state.
     *
     * Only the shuffle button calls this, and that button exists only while the feature flag is
     * on, so this cannot run for a player that has no shuffle.
     */
    internal fun toggleShuffleEnabled() {
        val enabled = uiState.updateAndGet {
            it.copy(isShuffleEnabled = !it.isShuffleEnabled)
        }.isShuffleEnabled
        Analytics.tracker.trackEvent(
            if (enabled) VideoPlayerShuffleEnabledEvent else VideoPlayerShuffleDisabledEvent
        )
        applyShuffleToPlayer(enabled)
        val previousSave = saveShuffleJob
        saveShuffleJob = applicationScope.launch {
            previousSave?.join()
            runCatching { setVideoShuffleEnabledUseCase(enabled) }
                .onFailure { Timber.e(it, "Failed to save the video shuffle state") }
        }
    }

    /**
     * Hands shuffle to the player and shows the queue in the order it will now play.
     *
     * Turning it off is always handed on, so a player that ended up shuffled can be put back.
     * A launch with no queue keeps the setting and applies it once one is built.
     */
    internal fun applyShuffleToPlayer(
        enabled: Boolean,
        items: List<VideoPlayerItem> = uiState.value.items,
    ) {
        addTimelineListener()
        val playerItemCount = mediaPlayerGateway.playerItemCount()
        if (enabled && (items.size < MINIMUM_SHUFFLE_QUEUE_SIZE || items.size != playerItemCount)) {
            // Shuffling a queue the player does not hold item for item would leave the two in
            // orders that cannot be matched up again.
            Timber.d("Shuffle not applied: ${items.size} rows, $playerItemCount player items")
            return
        }
        mediaPlayerGateway.setShuffleEnabled(enabled)
        if (enabled) {
            refreshQueueToPlaybackOrder(items)
        } else if (items.none { it.playerIndex == INVALID_VALUE }) {
            // Asking the player is not safe here: a rebuild in progress answers with fewer
            // items and the queue would be left shuffled with nothing to put it back. Rows the
            // player has no item for are not sorted at all, because a queue holding one was
            // never shuffled and sorting would move them to the front.
            updatePlaybackStatus(
                uiState.value.currentPlayingHandle,
                items.sortedBy { it.playerIndex },
            )
        }
    }

    /**
     * Puts the play order back when the queue falls below the size shuffle needs, so the
     * disabled button and the player agree. The saved setting is kept, so a queue large enough
     * to shuffle is shuffled again.
     */
    internal fun unshuffleTooSmallQueue(items: List<VideoPlayerItem> = uiState.value.items) {
        if (!uiState.value.isShuffleEnabled || !mediaPlayerGateway.isShuffleEnabled()) return
        if (items.isEmpty() || items.size >= MINIMUM_SHUFFLE_QUEUE_SIZE) return
        // A rebuild in progress shows a queue the player does not hold item for item; sorting
        // that one would put rows in an order the player never plays.
        if (items.size != mediaPlayerGateway.playerItemCount()) return
        applyShuffleToPlayer(enabled = false, items = items)
    }

    /** Added on every call; the player ignores a listener it already holds. */
    private fun addTimelineListener() {
        if (mediaPlayerGateway.addPlayerListener(timelineListener)) isTimelineListenerAdded = true
    }

    /** Shows the queue in the order the player will play it. */
    private fun refreshQueueToPlaybackOrder(items: List<VideoPlayerItem> = uiState.value.items) {
        // A rebuild passes through states where the player holds fewer items than the queue;
        // the count is asked for first so those do not walk the whole timeline.
        val playerItemCount = mediaPlayerGateway.playerItemCount()
        if (playerItemCount != items.size) {
            Timber.d("Queue not refreshed: $playerItemCount player items for ${items.size} rows")
            return
        }
        val order = mediaPlayerGateway.playbackOrderIndices()
        if (order.size != items.size) {
            Timber.d("Queue not refreshed: play order has ${order.size} entries for ${items.size} rows")
            return
        }
        val itemsByPlayerIndex = items.associateBy { it.playerIndex }
        val reordered = order.mapNotNull { itemsByPlayerIndex[it] }
        if (reordered.size != items.size) {
            Timber.d("Queue not refreshed: ${reordered.size} of ${items.size} rows matched a player index")
            return
        }
        updatePlaybackStatus(uiState.value.currentPlayingHandle, reordered)
    }

    /**
     * Read once here rather than where shuffle is used, because a feature flag fetched on a
     * synchronous path is an ANR source.
     */
    private fun loadShuffleFeatureFlag() {
        viewModelScope.launch {
            runCatching {
                val enabled = getFeatureFlagValueUseCase(ApiFeatures.VideoPlayerShuffle)
                if (enabled) restoreShuffleEnabled()
                uiState.update { it.copy(isShuffleFeatureEnabled = enabled) }
            }.onFailure {
                Timber.e(it, "Failed to load VideoPlayerShuffle feature flag")
            }
        }
    }

    /**
     * Applies the shuffle setting the user last chose.
     *
     * Called only while the shuffle feature flag is on, so a player without shuffle never reads
     * the preference.
     *
     * Runs before the flag reaches the state, so the button appears already carrying the saved
     * setting. Reading the preference afterwards would expose the button while this read is still
     * suspended, and a tap in that window would be overwritten by the value read before it.
     */
    private suspend fun restoreShuffleEnabled() {
        runCatching { monitorVideoShuffleEnabledUseCase().first() }
            .onSuccess { enabled ->
                uiState.update { it.copy(isShuffleEnabled = enabled) }
                // The player applies it on its next timeline change, which the queue build is.
                if (enabled) {
                    Analytics.tracker.trackEvent(VideoPlayerOpenedWithShuffleOnEvent)
                    applyShuffleToPlayer(enabled = true)
                }
            }
            .onFailure { Timber.e(it, "Failed to read the saved video shuffle state") }
    }

    private fun monitorConnectivity() {
        monitorConnectivityUseCase()
            .onEach { isConnected ->
                uiState.update {
                    it.copy(isConnected = isConnected)
                }
            }
            .catch { Timber.e(it) }
            .launchIn(viewModelScope)
    }

    private fun adapterTypeToNodeSourceType(): NodeSourceType =
        when (args.adapterType) {
            OFFLINE_ADAPTER -> NodeSourceType.OFFLINE
            RUBBISH_BIN_ADAPTER -> NodeSourceType.RUBBISH_BIN
            FOLDER_LINK_ADAPTER, FROM_ALBUM_SHARING -> NodeSourceType.FOLDER_LINK
            FROM_CHAT -> NodeSourceType.CHAT
            FILE_LINK_ADAPTER -> NodeSourceType.FILE_LINK
            FROM_IMAGE_VIEWER -> NodeSourceType.MEDIA_PLAYER_IMAGE_VIEWER
            VERSIONS_ADAPTER -> NodeSourceType.MEDIA_PLAYER_VERSIONS
            ZIP_ADAPTER -> NodeSourceType.MEDIA_PLAYER_ZIP_FILE
            else -> NodeSourceType.MEDIA_PLAYER_DEFAULT
        }

    /**
     * Moves playback off the node the user discarded, which the player would otherwise keep
     * showing: its stream still works after the node reaches the rubbish bin.
     *
     * The next item takes over, or the previous one at the end of the queue; with nothing left to
     * play the player closes.
     */
    private fun observeDiscardedPlayingNode() {
        viewModelScope.launch {
            monitorNodeUpdatesUseCase()
                .catch { Timber.e(it, "Failed to monitor node updates for the playing video") }
                .collect { update ->
                    val currentHandle = uiState.value.currentPlayingHandle
                    val changes = update.changes.entries
                        .firstOrNull { it.key.id.longValue == currentHandle }
                        ?.value ?: return@collect
                    val removed = NodeChanges.Remove in changes
                    val movedToRubbish = !removed && movedToRubbishBin(currentHandle, changes)
                    if (removed || movedToRubbish) movePlaybackOffDiscardedNode(movedToRubbish)
                }
        }
    }

    private suspend fun movedToRubbishBin(handle: Long, changes: List<NodeChanges>): Boolean {
        if (NodeChanges.Parent !in changes) return false
        return runCatching { isNodeInRubbishOrDeletedUseCase(handle) }
            .onFailure { Timber.e(it, "Failed to check whether the playing node was discarded") }
            .getOrDefault(false)
    }

    /**
     * Consumes [VideoPlayerUiState.playerClosedEvent] once the route has closed the player.
     */
    internal fun onPlayerClosedEventConsumed() {
        uiState.update { it.copy(playerClosedEvent = consumed) }
    }

    /**
     * The message is queued rather than posted, so it is still shown after the player closes.
     */
    private suspend fun movePlaybackOffDiscardedNode(movedToRubbish: Boolean) {
        if (uiState.value.playerClosedEvent == triggered) return
        if (removeBlockedItemAndNavigate()) return
        mediaPlayerGateway.playerStop()
        if (movedToRubbish) {
            runCatching {
                snackbarEventQueue.queueMessage(R.string.context_correctly_moved_to_rubbish)
            }.onFailure { Timber.e(it, "Failed to queue the rubbish bin message") }
        }
        uiState.update { it.copy(playerClosedEvent = triggered) }
    }

    private fun updateNameWhenNodeUpdates() {
        viewModelScope.launch {
            monitorNodeUpdatesUseCase().filter {
                it.changes.entries.any { (node, changeList) ->
                    node is FileNode && node.type is VideoFileTypeInfo &&
                            NodeChanges.Name in changeList
                }
            }.map { nodeUpdate -> nodeUpdate.changes }
                .catch {
                    Timber.e(it)
                }.collectLatest { changes ->
                    val currentHandle = uiState.value.currentPlayingHandle
                    val renamedNode = changes.entries
                        .firstOrNull { (node, changeList) ->
                            node.id.longValue == currentHandle &&
                                    NodeChanges.Name in changeList
                        }?.key
                    uiState.update { state ->
                        state.copy(
                            metadata = renamedNode
                                ?.let { state.metadata.copy(nodeName = it.name) }
                                ?: state.metadata,
                            currentPlayingItemName = renamedNode?.name
                                ?: state.currentPlayingItemName,
                        )
                    }
                }
        }
    }

    /**
     * Setup transfer listener
     */
    private fun setupTransferListener() =
        viewModelScope.launch {
            monitorTransferEventsUseCase()
                .filter {
                    it is TransferEvent.TransferTemporaryErrorEvent
                            && it.transfer.nodeHandle == uiState.value.currentPlayingHandle
                }
                .catch { Timber.e(it) }
                .collect { event ->
                    when (val error = (event as TransferEvent.TransferTemporaryErrorEvent).error) {
                        is QuotaExceededMegaException -> {
                            if (!event.transfer.isForeignOverQuota && error.value != 0L) {
                                viewModelScope.launch { broadcastTransferOverQuotaUseCase(true) }
                            }
                        }

                        is BlockedMegaException -> {
                            uiState.update { it.copy(blockedError = triggered) }
                        }

                        else -> {}
                    }
                }
        }

    private fun handleHiddenNodesUIFlow() {
        combine(
            monitorAccountDetailUseCase(),
            monitorShowHiddenItemsUseCase(),
        ) { accountDetail, showHiddenItems ->
            val accountType = accountDetail.levelDetail?.accountType
            val businessStatus =
                if (accountType?.isBusinessAccount == true) {
                    getBusinessStatusUseCase()
                } else null

            uiState.update {
                it.copy(
                    accountType = accountType,
                    isBusinessAccountExpired = businessStatus == BusinessAccountStatus.Expired,
                    hiddenNodeEnabled = true,
                    showHiddenItems = showHiddenItems,
                )
            }
        }.catch { Timber.e(it) }
            .launchIn(viewModelScope)
    }

    private fun monitorIsHiddenNodesOnboarded() {
        viewModelScope.launch {
            val isHiddenNodesOnboarded = isHiddenNodesOnboardedUseCase()
            uiState.update {
                it.copy(isHiddenNodesOnboarded = isHiddenNodesOnboarded)
            }
        }
    }

    internal fun initVideoPlayerData(intent: Intent?) {
        currentIntent = intent
        checkPlaybackPositionBeforePlayback(args.handle) {
            initVideoPlaybackSources()
        }
        hasCheckedPlaybackPosition = true
    }

    private fun initVideoPlaybackSources() {
        // onNewIntent re-enters this with the same ViewModel, so a build already resolving a
        // queue would otherwise keep running alongside the new one, doubling the work in flight.
        playbackSourcesJob?.cancel()
        playbackSourcesJob = viewModelScope.launch {
            runCatching {
                buildPlaybackSources(currentIntent)
            }.onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to build playback sources")
            }
            runCatching {
                trackPlaybackPositionUseCase(::currentVideoPlaybackInfo)
            }.onFailure {
                if (it is CancellationException) throw it
                Timber.e(it, "Failed to track playback position")
            }
        }
    }

    private suspend fun buildPlaybackSources(intent: Intent?) {
        if (intent == null || !validateIntent(intent)) return

        val uri = intent.data
        val currentPlayingHandle = intent.getLongExtra(INTENT_EXTRA_KEY_HANDLE, INVALID_HANDLE)
        val currentPlayingFileName = intent.getStringExtra(INTENT_EXTRA_KEY_FILE_NAME).orEmpty()
        val fileExtension = currentPlayingFileName.substringAfterLast(".", "").lowercase()
        when (fileExtension) {
            "mp4" -> Analytics.tracker.trackEvent(VideoPlaybackMp4StartedEvent)
            "avi" -> Analytics.tracker.trackEvent(VideoPlaybackAviStartedEvent)
            "mkv" -> Analytics.tracker.trackEvent(VideoPlaybackMkvStartedEvent)
            "mov" -> Analytics.tracker.trackEvent(VideoPlaybackMovStartedEvent)
            else -> Analytics.tracker.trackEvent(VideoPlaybackOtherStartedEvent)
        }
        needStopStreamingServer =
            intent.getBooleanExtra(INTENT_EXTRA_KEY_NEED_STOP_HTTP_SERVER, false)
        playerRetry = 0

        val currentPlayingUri =
            getCurrentPlayingUri(uri, args.adapterType, currentPlayingHandle)
        if (currentPlayingUri == null) {
            logInvalidParam("folder link uri is null")
            return
        }

        val currentPlayingMediaItem = MediaItem.Builder()
            .setUri(currentPlayingUri)
            .setMediaId(currentPlayingHandle.toString())
            .setCustomCacheKey(mediaCacheKeyMapper(currentPlayingHandle, currentPlayingUri))
            .build()

        updateStateWithMediaItem(
            mediaItem = currentPlayingMediaItem,
            fileName = currentPlayingFileName,
            currentPlayingHandle = currentPlayingHandle
        )

        if (!intent.getBooleanExtra(INTENT_EXTRA_KEY_IS_PLAYLIST, true)) {
            setPlayingItem(currentPlayingHandle, currentPlayingFileName)
            return
        }

        if (args.adapterType != OFFLINE_ADAPTER && args.adapterType != ZIP_ADAPTER) {
            needStopStreamingServer =
                needStopStreamingServer || setupStreamingServer(args.adapterType)
        }

        withContext(ioDispatcher) {
            handlePlaybackSourceByLaunchSource(intent, args.adapterType, currentPlayingHandle)
        }
    }

    private fun validateIntent(intent: Intent): Boolean {
        val isValid = when {
            !intent.getBooleanExtra(INTENT_EXTRA_KEY_REBUILD_PLAYLIST, true) -> {
                logInvalidParam("Rebuild playlist param is false")
                false
            }

            intent.getIntExtra(INTENT_EXTRA_KEY_ADAPTER_TYPE, INVALID_VALUE) == INVALID_VALUE -> {
                logInvalidParam("Launch source is invalid")
                false
            }

            intent.data == null -> {
                logInvalidParam("URI is null")
                false
            }

            intent.getLongExtra(INTENT_EXTRA_KEY_HANDLE, INVALID_HANDLE) == INVALID_HANDLE -> {
                logInvalidParam("The first playing video handle is invalid")
                false
            }

            intent.getStringExtra(INTENT_EXTRA_KEY_FILE_NAME) == null -> {
                logInvalidParam("The first playing video file name is null")
                false
            }

            else -> true
        }
        return isValid
    }

    private fun logInvalidParam(message: String) {
        Timber.d("Build playback sources failed: $message")
        uiState.update { it.copy(retryFailedEvent = triggered) }
    }

    private suspend fun setupStreamingServer(launchSource: Int): Boolean {
        val isServerRunning = httpServerIsRunningUseCase(launchSource == FOLDER_LINK_ADAPTER)
        if (isServerRunning != 0) return false

        httpServerStartUseCase(launchSource == FOLDER_LINK_ADAPTER)
        return true
    }

    private suspend fun getCurrentPlayingUri(uri: Uri?, launchSource: Int, handle: Long) =
        when (launchSource) {
            FOLDER_LINK_ADAPTER -> {
                val url = getLocalFolderLinkUseCase(handle)
                url?.toUri()
            }

            else -> uri
        }

    private fun updateStateWithMediaItem(
        mediaItem: MediaItem,
        fileName: String,
        currentPlayingHandle: Long,
    ) {
        MediaPlaySources(
            mediaItems = listOf(mediaItem),
            newIndexForCurrentItem = INVALID_VALUE,
            nameToDisplay = fileName
        ).also { sources ->
            uiState.update {
                it.copy(
                    mediaPlaySources = sources,
                    currentPlayingHandle = currentPlayingHandle
                )
            }
            buildPlaybackSourcesForPlayer(sources)
        }
    }

    private fun buildPlaybackSourcesForPlayer(mediaPlaySources: MediaPlaySources) =
        viewModelScope.launch(mainDispatcher) {
            Timber.d("Playback sources: ${mediaPlaySources.mediaItems.size} items")
            if (uiState.value.isShuffleFeatureEnabled) addTimelineListener()
            with(mediaPlayerGateway) {
                buildPlaySources(mediaPlaySources)
                setPlayWhenReady(
                    mediaPlaySources.isRestartPlaying &&
                            !uiState.value.showSubTitlesOptions &&
                            !isPausedByUser
                )
                playerPrepare()
            }
            // Apply the seek during BUFFERING so it is queued by ExoPlayer and executed on
            // STATE_READY. The subsequent STATE_READY callback in onPlaybackStateChanged will
            // find playbackPosition = null (already cleared here) and be a no-op.
            applyPendingSavedPlaybackPositionSeek()
            mediaPlaySources.nameToDisplay?.let { name ->
                uiState.update {
                    it.copy(
                        currentPlayingItemName = name,
                        metadata = Metadata(
                            null, null, null, nodeName = name
                        )
                    )
                }
            }
        }

    private suspend fun setPlayingItem(handle: Long, fileName: String?) {
        val node = getVideoNodeByHandleUseCase(handle)
        val playingItem = videoPlayerItemMapper(
            nodeHandle = handle,
            nodeName = fileName.orEmpty(),
            type = MediaQueueItemType.Playing,
            size = node?.size ?: INVALID_SIZE,
            duration = node?.duration ?: 0.seconds,
            isSensitive = if (node == null) {
                false
            } else {
                node.isMarkedSensitive || node.isSensitiveInherited
            }
        )

        uiState.update { it.copy(items = listOf(playingItem)) }
    }

    private suspend fun handlePlaybackSourceByLaunchSource(
        intent: Intent,
        launchSource: Int,
        playingHandle: Long,
    ) {
        when (launchSource) {
            OFFLINE_ADAPTER -> handleOfflineSource(intent, playingHandle)
            ZIP_ADAPTER -> handleZipSource(intent, playingHandle)
            else -> handleGeneralSource(intent, launchSource, playingHandle)
        }
    }

    private suspend fun handleOfflineSource(intent: Intent, playingHandle: Long) {
        val parentId = intent.getIntExtra(INTENT_EXTRA_KEY_PARENT_ID, -1)
        val title = if (parentId == -1) {
            context.getString(R.string.section_saved_for_offline_new)
        } else {
            runCatching {
                getOfflineNodeInformationByIdUseCase(parentId)
            }.getOrNull()?.name.orEmpty()
        }
        buildPlaybackSourcesByOfflineNodes(title, parentId, playingHandle)
    }

    private suspend fun buildPlaybackSourcesByOfflineNodes(
        title: String,
        parentId: Int,
        firstPlayHandle: Long,
    ) {
        runCatching {
            getOfflineNodesByParentIdUseCase(parentId)
        }.onSuccess { list ->
            val mediaItems = mutableListOf<MediaItem>()
            var currentPlayingIndex = -1
            val videoPlayerItems = list.filter {
                it.fileTypeInfo is VideoFileTypeInfo && it.fileTypeInfo?.isSupported == true
            }.mapIndexed { index, item ->
                if (item.handle.toLong() == firstPlayHandle) currentPlayingIndex = index

                runCatching { item.absolutePath.toUri() }.getOrNull()?.let {
                    mediaItems.add(
                        MediaItem.Builder()
                            .setUri(it)
                            .setMediaId(item.handle)
                            .build()
                    )
                }

                videoPlayerItemMapper(
                    nodeHandle = item.handle.toLong(),
                    nodeName = item.name,
                    type = getMediaQueueItemType(index, currentPlayingIndex),
                    size = item.totalSize,
                    duration = (item.fileTypeInfo as? VideoFileTypeInfo)?.duration ?: 0.seconds,
                    isSensitive = false
                )
            }

            if (videoPlayerItems.isNotEmpty() && mediaItems.isNotEmpty()) {
                updatePlaybackSources(
                    videoPlayerItems = videoPlayerItems,
                    mediaItems = mediaItems,
                    title = title,
                    currentPlayingIndex = currentPlayingIndex,
                    firstPlayHandle = firstPlayHandle
                )
            }
        }.onFailure {
            Timber.e(it)
        }
    }

    private suspend fun handleZipSource(intent: Intent, playingHandle: Long) {
        intent.getStringExtra(INTENT_EXTRA_KEY_OFFLINE_PATH_DIRECTORY)?.let { zipPath ->
            buildPlaybackSourcesByFiles(zipPath, playingHandle)
        }
    }

    private fun getMediaQueueItemType(currentIndex: Int, playingIndex: Int) =
        when {
            currentIndex == playingIndex -> MediaQueueItemType.Playing
            playingIndex == -1 || currentIndex < playingIndex -> MediaQueueItemType.Previous
            else -> MediaQueueItemType.Next
        }

    /**
     * [mediaItems] with the currently playing item put back when its node produced none.
     *
     * The video is already playing from the launch URI before the queue is built, so leaving
     * it out would make the player drop what the user opened.
     *
     * Assumes a node handle appears at most once in a queue. `seekToByHandle`,
     * `removeSelectedItems` and `removeBlockedItemAndNavigate` assume the same, so a repeated
     * handle already breaks the queue elsewhere; this does not make it worse.
     */
    private fun withCurrentItemRestored(
        videoPlayerItems: List<VideoPlayerItem>,
        mediaItems: List<MediaItem>,
        firstPlayHandle: Long,
    ): List<MediaItem> {
        if (mediaItems.any { it.mediaId.toLongOrNull() == firstPlayHandle }) return mediaItems
        val playing = uiState.value.mediaPlaySources?.mediaItems
            ?.firstOrNull { it.mediaId.toLongOrNull() == firstPlayHandle }
        if (playing == null) {
            Timber.d("Playing item $firstPlayHandle is not loaded; the player will restart")
            return mediaItems
        }
        val row = videoPlayerItems.indexOfFirst { it.nodeHandle == firstPlayHandle }
        if (row == -1) {
            Timber.d("Playing item $firstPlayHandle has no queue row; the player will restart")
            return mediaItems
        }
        // Counted, not taken from the row: rows before this one that produced no MediaItem
        // are absent here, so the row number is not a position in this list.
        val handlesBefore = videoPlayerItems.take(row).mapTo(mutableSetOf()) { it.nodeHandle }
        val position = mediaItems.count { it.mediaId.toLongOrNull() in handlesBefore }
        return mediaItems.toMutableList().apply { add(position, playing) }
    }

    private fun updatePlaybackSources(
        videoPlayerItems: List<VideoPlayerItem>,
        mediaItems: List<MediaItem>,
        title: String,
        currentPlayingIndex: Int,
        firstPlayHandle: Long,
    ) {
        val playerItems = withCurrentItemRestored(videoPlayerItems, mediaItems, firstPlayHandle)

        // MediaItem.mediaId carries the node handle; on a repeated handle the first media item
        // wins, the way seekToByHandle resolves a handle.
        val playerIndexByHandle = buildMap {
            playerItems.forEachIndexed { index, mediaItem ->
                mediaItem.mediaId.toLongOrNull()?.let { putIfAbsent(it, index) }
            }
        }

        val mediaPlaySources = MediaPlaySources(
            mediaItems = playerItems,
            newIndexForCurrentItem = playerIndexByHandle[firstPlayHandle] ?: INVALID_VALUE,
            nameToDisplay = null
        )

        val updatedItems = videoPlayerItems.mapIndexed { index, item ->
            val newType = when {
                index == currentPlayingIndex -> MediaQueueItemType.Playing
                index < currentPlayingIndex -> MediaQueueItemType.Previous
                else -> MediaQueueItemType.Next
            }
            // A row the player has no item for is given INVALID_VALUE, which the seek guard
            // rejects, so tapping it does nothing instead of starting another video.
            val playerIndex = playerIndexByHandle[item.nodeHandle] ?: INVALID_VALUE
            item.takeIf { it.type == newType && it.playerIndex == playerIndex }
                ?: item.copy(type = newType, playerIndex = playerIndex)
        }

        uiState.update {
            it.copy(
                items = updatedItems,
                mediaPlaySources = mediaPlaySources,
                playQueueTitle = title,
                currentPlayingIndex = currentPlayingIndex,
                currentPlayingHandle = firstPlayHandle,
                currentPlayingItemName = args.fileName
            )
        }
        buildPlaybackSourcesForPlayer(mediaPlaySources)
    }

    private suspend fun buildPlaybackSourcesByFiles(zipPath: String, firstPlayHandle: Long) {
        runCatching {
            val (title, files) = getFileByPathUseCase(zipPath).let { zipFile ->
                zipFile?.parentFile?.name.orEmpty() to zipFile?.listFiles()?.toList().orEmpty()
            }
            val mediaItems = mutableListOf<MediaItem>()
            var currentPlayingIndex = -1
            val videoPlayerItems = files.filter {
                it.isFile && getFileTypeInfoByNameUseCase(it.name) is VideoFileTypeInfo
            }.mapIndexed { index, file ->
                if (file.name.hashCode().toLong() == firstPlayHandle) currentPlayingIndex = index

                mediaItems.add(
                    MediaItem.Builder()
                        .setUri(FileUtil.getUriForFile(context, file))
                        .setMediaId(file.name.hashCode().toString())
                        .build()
                )

                videoPlayerItemMapper(
                    nodeHandle = file.name.hashCode().toLong(),
                    nodeName = file.name,
                    type = getMediaQueueItemType(index, currentPlayingIndex),
                    size = file.length(),
                    duration = 0.seconds,
                    isSensitive = false
                )
            }

            if (videoPlayerItems.isNotEmpty() && mediaItems.isNotEmpty()) {
                updatePlaybackSources(
                    videoPlayerItems = videoPlayerItems,
                    mediaItems = mediaItems,
                    title = title,
                    currentPlayingIndex = currentPlayingIndex,
                    firstPlayHandle = firstPlayHandle
                )
            }
        }.onFailure {
            Timber.e(it)
        }
    }

    private suspend fun handleGeneralSource(
        intent: Intent,
        launchSource: Int,
        playingHandle: Long,
    ) {
        val parentHandle = intent.getLongExtra(INTENT_EXTRA_KEY_PARENT_NODE_HANDLE, INVALID_HANDLE)
        val order = getSortOrderFromIntent(intent)
        val orderedHandlesFromViewer =
            intent.getLongArrayExtra(INTENT_EXTRA_KEY_HANDLES_NODES_SEARCH)
        val (title, videoNodes) = when (launchSource) {
            VIDEO_BROWSE_ADAPTER ->
                context.getString(R.string.sortby_type_video_first) to getVideoNodesUseCase(order)

            RECENTS_ADAPTER, RECENTS_BUCKET_ADAPTER -> {
                val videoNodes = intent.getLongArrayExtra(NODE_HANDLES)?.let { handles ->
                    getVideoNodesByHandlesUseCase(handles.toList())
                }.orEmpty()
                context.getString(R.string.section_recents) to videoNodes
            }

            FOLDER_LINK_ADAPTER -> {
                val parentNode = if (parentHandle == INVALID_HANDLE) {
                    getRootNodeFromMegaApiFolderUseCase()
                } else {
                    getParentNodeFromMegaApiFolderUseCase(parentHandle)
                }

                val videoNodes = parentNode?.let {
                    getVideosByParentHandleFromMegaApiFolderUseCase(
                        parentHandle = it.id.longValue,
                        order = order
                    )
                }.orEmpty()

                (parentNode?.name.orEmpty()) to videoNodes
            }

            SEARCH_BY_ADAPTER -> {
                val title = intent.getStringExtra(INTENT_EXTRA_KEY_MEDIA_QUEUE_TITLE).orEmpty()
                val videoNodes = intent.getLongArrayExtra(INTENT_EXTRA_KEY_HANDLES_NODES_SEARCH)
                    ?.let { handles ->
                        getVideoNodesByHandlesUseCase(handles.toList())
                    }.orEmpty()
                title to videoNodes
            }

            // The image preview passes its own ordered video list when its browsing context
            // (e.g. the Timeline's date order) differs from the storage-folder order, so
            // "next" follows the order the user was actually browsing in. Without handles
            // FROM_IMAGE_VIEWER falls through to the folder-based branch below — this
            // guarded branch must stay above it.
            FROM_IMAGE_VIEWER if orderedHandlesFromViewer != null -> {
                val title = intent.getStringExtra(INTENT_EXTRA_KEY_MEDIA_QUEUE_TITLE).orEmpty()
                title to getVideoNodesByHandlesUseCase(orderedHandlesFromViewer.toList())
            }

            FILE_BROWSER_ADAPTER,
            RUBBISH_BIN_ADAPTER,
            BACKUPS_ADAPTER,
            LINKS_ADAPTER,
            INCOMING_SHARES_ADAPTER,
            OUTGOING_SHARES_ADAPTER,
            CONTACT_FILE_ADAPTER,
            FROM_MEDIA_DISCOVERY,
            FROM_IMAGE_VIEWER,
            FROM_ALBUM_SHARING,
            FAVOURITES_ADAPTER,
                -> {
                when (launchSource) {
                    LINKS_ADAPTER if parentHandle == INVALID_HANDLE ->
                        context.getString(sharedR.string.shares_screen_links_shares_tab_title) to getVideoNodesFromPublicLinksUseCase(
                            order
                        )

                    INCOMING_SHARES_ADAPTER if parentHandle == INVALID_HANDLE ->
                        context.getString(sharedR.string.shares_screen_incoming_shares_tab_title) to getVideoNodesFromInSharesUseCase(
                            order
                        )

                    OUTGOING_SHARES_ADAPTER if parentHandle == INVALID_HANDLE ->
                        context.getString(sharedR.string.shares_screen_outgoing_shares_tab_title) to getVideoNodesFromOutSharesUseCase(
                            lastHandle = INVALID_HANDLE,
                            order = order
                        )

                    CONTACT_FILE_ADAPTER if parentHandle == INVALID_HANDLE -> {
                        intent.getStringExtra(Constants.INTENT_EXTRA_KEY_CONTACT_EMAIL)
                            ?.let { email ->
                                val videoNodes = getVideoNodesByEmailUseCase(email).orEmpty()
                                val userName = getUserNameByEmailUseCase(email)
                                val title = if (userName == null) {
                                    ""
                                } else {
                                    "${context.getString(R.string.title_incoming_shares_with_explorer)} $userName"
                                }
                                title to videoNodes
                            } ?: ("" to emptyList())
                    }

                    else -> {
                        val parentNode =
                            if (parentHandle == INVALID_HANDLE) {
                                when (launchSource) {
                                    RUBBISH_BIN_ADAPTER -> getRubbishNodeUseCase()
                                    BACKUPS_ADAPTER -> getBackupsNodeUseCase()
                                    else -> getRootNodeUseCase()
                                }
                            } else {
                                getVideoNodeByHandleUseCase(parentHandle)
                            }
                        val title =
                            if (parentHandle == INVALID_HANDLE) {
                                context.getString(
                                    when (launchSource) {
                                        RUBBISH_BIN_ADAPTER -> sharedR.string.general_section_rubbish_bin
                                        BACKUPS_ADAPTER -> R.string.home_side_menu_backups_title
                                        else -> R.string.section_cloud_drive
                                    }
                                )
                            } else {
                                parentNode?.name
                            }.orEmpty()

                        val videoNodes = parentNode?.let {
                            if (launchSource == FROM_MEDIA_DISCOVERY) {
                                getVideosBySearchTypeUseCase(
                                    handle = it.id.longValue,
                                    recursive = monitorSubFolderMediaDiscoverySettingsUseCase().first(),
                                    order = order
                                )
                            } else {
                                getVideoNodesByParentHandleUseCase(
                                    parentHandle = it.id.longValue,
                                    order = order
                                )
                            }
                        }.orEmpty()

                        title to videoNodes
                    }
                }
            }

            else -> {
                "" to emptyList()
            }
        }

        if (videoNodes.isNotEmpty()) {
            val filteredVideoNodes = filterNonSensitiveNodes(videoNodes.filterTakeDownNodes())
            if (filteredVideoNodes.isNotEmpty()) {
                buildPlaybackSourcesByNodes(title, filteredVideoNodes, playingHandle, launchSource)
            }
        }
    }

    private fun List<TypedVideoNode>.filterTakeDownNodes(): List<TypedVideoNode> =
        filter { !it.isTakenDown }

    private suspend fun filterNonSensitiveNodes(nodes: List<TypedVideoNode>): List<TypedVideoNode> {
        val state = uiState.value
        val showHiddenItems = runCatching {
            (state.showHiddenItems ?: monitorShowHiddenItemsUseCase().firstOrNull()) == true
        }.getOrDefault(false)

        val (accountType, isExpired) = runCatching {
            state.accountType?.let {
                it to state.isBusinessAccountExpired
            } ?: run {
                val account = monitorAccountDetailUseCase().firstOrNull()?.levelDetail?.accountType
                val businessStatus = if (account?.isBusinessAccount == true) {
                    getBusinessStatusUseCase()
                } else null
                account to (businessStatus == BusinessAccountStatus.Expired)
            }
        }.getOrDefault(null to false)

        return when {
            accountType == null -> if (showHiddenItems) {
                nodes
            } else {
                nodes.filter { !it.isMarkedSensitive && !it.isSensitiveInherited }
            }

            showHiddenItems || !accountType.isPaid || isExpired -> nodes
            else -> nodes.filter { !it.isMarkedSensitive && !it.isSensitiveInherited }
        }
    }

    private fun getSortOrderFromIntent(intent: Intent): SortOrder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(
                INTENT_EXTRA_KEY_ORDER_GET_CHILDREN,
                SortOrder::class.java
            ) ?: SortOrder.ORDER_DEFAULT_ASC
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(INTENT_EXTRA_KEY_ORDER_GET_CHILDREN) as SortOrder?
                ?: SortOrder.ORDER_DEFAULT_ASC
        }

    private suspend fun buildPlaybackSourcesByNodes(
        title: String,
        videoNodes: List<TypedVideoNode>,
        firstPlayHandle: Long,
        launchSource: Int,
    ) = coroutineScope {
        val currentPlayingIndex =
            videoNodes.indexOfFirst { it.id.longValue == firstPlayHandle }
        // Resolving each node's playback URI checks for a local copy (per-file I/O, with a
        // fingerprint computed over the file's content when a candidate exists) or asks the
        // SDK for a streaming link. Done sequentially this takes minutes on 1000+ item
        // queues, so the per-node work runs concurrently, bounded to keep I/O sane.
        val semaphore = Semaphore(BUILD_PLAYBACK_SOURCES_CONCURRENCY)
        val builtItems = videoNodes.mapIndexed { index, node ->
            async {
                semaphore.withPermit {
                    runCatching {
                        val mediaItem = getMediaItemForNode(node, launchSource)
                        val videoPlayerItem = videoPlayerItemMapper(
                            nodeHandle = node.id.longValue,
                            nodeName = node.name,
                            type = getMediaQueueItemType(index, currentPlayingIndex),
                            size = node.size,
                            duration = node.duration,
                            isSensitive = node.isMarkedSensitive || node.isSensitiveInherited
                        )
                        videoPlayerItem to mediaItem
                    }.onFailure {
                        // Cancellation must propagate (and not spam the log with one
                        // entry per in-flight item when the player is left mid-build).
                        if (it is CancellationException) throw it
                        Timber.e(it)
                    }.getOrNull()
                }
            }
        }.awaitAll().filterNotNull()

        // A node with no media item gets no row, except the one being played.
        val playableItems = builtItems.filter {
            it.second != null || it.first.nodeHandle == firstPlayHandle
        }

        val playingIndexInQueue =
            playableItems.indexOfFirst { it.first.nodeHandle == firstPlayHandle }
        val playerItems = playableItems.map { it.first }
        val mediaItems = playableItems.mapNotNull { it.second }

        // Handing the player an empty list replaces its sources, which stops the video that is
        // already playing. The item being played is kept as a row even without a media item,
        // so the rows alone do not say whether there is anything to play.
        if (playerItems.isEmpty() || mediaItems.isEmpty()) {
            Timber.d(
                "Playback sources not updated: ${playerItems.size} rows, ${mediaItems.size} media items"
            )
            return@coroutineScope
        }
        updatePlaybackSources(
            videoPlayerItems = playerItems,
            mediaItems = mediaItems,
            title = title,
            currentPlayingIndex = playingIndexInQueue,
            firstPlayHandle = firstPlayHandle
        )
    }

    private suspend fun getMediaItemForNode(node: TypedVideoNode, launchSource: Int) =
        localPathLookups.withPermit { getLocalFilePathUseCase(node) }.let { localPath ->
            if (localPath != null && isLocalFile(node, localPath)) {
                MediaItem.Builder()
                    .setUri(FileUtil.getUriForFile(context, File(localPath)))
                    .setMediaId(node.id.longValue.toString())
                    .build()
            } else {
                when (launchSource) {
                    FOLDER_LINK_ADAPTER -> getLocalFolderLinkUseCase(node.id.longValue)
                    else -> getLocalLinkFromMegaApiUseCase(node.id.longValue)
                }?.let { url ->
                    val uri = url.toUri()
                    MediaItem.Builder()
                        .setUri(uri)
                        .setMediaId(node.id.longValue.toString())
                        .setCustomCacheKey(mediaCacheKeyMapper(node.id.longValue, uri))
                        .build()
                }
            }
        }

    private suspend fun isLocalFile(node: TypedFileNode, localPath: String): Boolean {
        val isFingerPrintAvailable =
            node.fingerprint?.let { it == getFingerprintUseCase(localPath) } == true
        return isOnMegaDownloads(node) || isFingerPrintAvailable
    }

    private suspend fun isOnMegaDownloads(node: TypedFileNode): Boolean =
        File(getDownloadLocationOrDefaultUseCase(), node.name).let { file ->
            FileUtil.isFileAvailable(file) && file.length() == node.size
        }

    /**
     * onCleared
     */
    override fun onCleared() {
        super.onCleared()
        clear()
    }

    /**
     * Clear the state and flying task of this class, should be called in onDestroy.
     */
    private fun clear() {
        if (isTimelineListenerAdded) {
            mediaPlayerGateway.removePlayerListener(timelineListener)
            isTimelineListenerAdded = false
        }
        searchJob?.cancel()
        saveRecentlyUsedItemIfQualifies()
        // Taken here rather than inside the coroutine: by the time that is scheduled the player
        // can already be released, and the final position would be lost.
        saveVideoPlaybackInfo(currentVideoPlaybackInfo())
        applicationScope.launch {
            if (needStopStreamingServer) {
                httpServerStopUseCase()
            }
        }
    }

    private fun currentVideoPlaybackInfo() = MediaPlaybackInfo(
        mediaHandle = mediaPlayerGateway.getCurrentMediaItem()?.mediaId?.toLongOrNull()
            ?: MediaPlaybackInfo.INVALID_MEDIA_HANDLE,
        totalDuration = mediaPlayerGateway.getCurrentItemDuration(),
        currentPosition = mediaPlayerGateway.getCurrentPlayingPosition(),
        mediaType = MediaType.Video,
    ).also {
        if (it.mediaHandle != MediaPlaybackInfo.INVALID_MEDIA_HANDLE) {
            lastTrackedPlaybackInfo = it
            playedPastThresholdTracker.track(it)
        }
    }

    /**
     * Saves the player's current position immediately on every event that interrupts playback or
     * leaves the player (pause, seek, track change, app backgrounding, exit), so the periodic save
     * interval only bounds how much position is lost on a hard kill or crash.
     */
    private fun forceSaveVideoPlaybackInfo() = saveVideoPlaybackInfo(currentVideoPlaybackInfo())

    /**
     * The position jumped within the item that is already playing: the user seeked, or a
     * repeat-one loop restarted it.
     */
    internal fun onPlaybackPositionJumped() = forceSaveVideoPlaybackInfo()

    /**
     * Playback left an item. Its final position is saved against the duration of the last tracked
     * snapshot, because the player already reports the duration of the item it moved to.
     */
    internal fun onMediaItemLeft(handle: String?, positionMs: Long) {
        val leftHandle = handle?.toLongOrNull() ?: return
        val info = lastTrackedPlaybackInfo?.takeIf { it.mediaHandle == leftHandle } ?: return
        lastTrackedPlaybackInfo = null
        saveVideoPlaybackInfo(info.copy(currentPosition = positionMs))
    }

    private fun saveVideoPlaybackInfo(info: MediaPlaybackInfo) {
        if (playedPastThresholdTracker.isStartOfUnplayedItem(info) || info == lastSavedPlaybackInfo) return
        lastSavedPlaybackInfo = info
        applicationScope.launch {
            runCatching { saveVideoPlaybackInfoUseCase(info) }
                .onFailure { Timber.e(it, "Failed to save the video playback info") }
            runCatching { savePlaybackTimesUseCase() }
                .onFailure { Timber.e(it, "Failed to flush the playback times") }
        }
    }

    /**
     * Decide whether the current item belongs in the Continue Where Left Off index when the
     * user leaves the player (or playback ends).
     *
     * Caveat: in repeat mode ExoPlayer may loop directly without firing STATE_ENDED, or fire
     * it after position has wrapped to 0. In that case the ticker path is the source of truth.
     */
    private fun saveRecentlyUsedItemIfQualifies() {
        val handle = mediaPlayerGateway.getCurrentMediaItem()?.mediaId?.toLongOrNull() ?: return
        val duration = mediaPlayerGateway.getCurrentItemDuration()
        val position = mediaPlayerGateway.getCurrentPlayingPosition()
        val fileName = uiState.value.metadata.nodeName
        applicationScope.launch {
            runCatching {
                saveRecentlyUsedMediaItemIfQualifiesUseCase(
                    nodeHandle = handle,
                    type = RecentlyUsedType.Video,
                    fileName = fileName,
                    durationMs = duration,
                    positionMs = position,
                )
            }.onFailure { Timber.e(it, "Failed to update CWLO item on leave") }
        }
    }

    internal fun updateMetadata(metadata: Metadata) =
        uiState.update { it.copy(metadata = metadata) }

    internal fun onMediaItemTransition(handle: String?, isUpdateName: Boolean) {
        updateCurrentPlayingVideoSize(null)
        if (handle == null) return
        playerRetry = 0
        if (isPausedByUser) {
            isPausedByUser = false
        }
        if (uiState.value.currentPlayingHandle != handle.toLong())
            Analytics.tracker.trackEvent(VideoPlayerIsActivatedEvent)
        updateCurrentPlayingHandle(handle.toLong(), isUpdateName)
        saveVideoWatchedTime()
        val recoveringFromError = uiState.value.isRecoveringFromPlayerError()
        uiState.update {
            it.copy(
                isVideoNotRendered = false,
                playerErrorType = null,
                overQuotaPosterPath = null,
            )
        }
        if (recoveringFromError) mediaPlayerGateway.prepareIfIdle()
        if (uiState.value.isStreamingPausedForOverQuota) {
            loadOverQuotaPoster()
        }
        if (isUpdateName) {
            val items = uiState.value.items
            val playingIndex = items.indexOfFirst { it.nodeHandle == handle.toLong() }
            if (playingIndex == -1) return
            val nodeName = items[playingIndex].nodeName
            //After the video transition, clear the subtitle info
            clearSubtitleInfo(handle.toLong())
            uiState.update {
                it.copy(
                    currentPlayingItemName = nodeName,
                    metadata = Metadata(null, null, null, nodeName)
                )
            }
        }
    }

    /**
     * True when the previous item left the player in an error state. Excludes the over quota
     * pause, because preparing re-requests the stream and makes the SDK raise the quota warning
     * again.
     */
    private fun VideoPlayerUiState.isRecoveringFromPlayerError() =
        playerErrorType != null && !isStreamingPausedForOverQuota

    internal fun updateCurrentPlayingVideoSize(videoSize: VideoSize?) =
        uiState.update { it.copy(currentPlayingVideoSize = videoSize) }

    internal fun updateCurrentPlayingHandle(
        handle: Long,
        isCheckPlaybackPosition: Boolean,
        items: List<VideoPlayerItem>? = null,
    ) {
        viewModelScope.launch {
            savePlaybackTimesUseCase()
            handlePlaybackPositionAfterVideoTransition(handle, isCheckPlaybackPosition)
            // Read after the suspending calls: the queue can be reordered while they run, and
            // a list taken before them would put the old order back.
            updatePlaybackStatus(handle, items ?: uiState.value.items)
        }
    }

    private fun handlePlaybackPositionAfterVideoTransition(
        handle: Long,
        isCheckPlaybackPosition: Boolean,
    ) {
        //If hasCheckedPlaybackPosition is true, avoid checking playback position again
        if (!hasCheckedPlaybackPosition && isCheckPlaybackPosition) {
            // Pause the video before check playback position
            mediaPlayerGateway.setPlayWhenReady(false)
            checkPlaybackPositionBeforePlayback(handle) {
                // Apply the seek here, inside the callback, where the position is guaranteed
                // to already be stored in state. This avoids the race condition where ExoPlayer
                // could reach STATE_READY before the position coroutine completes, which would
                // cause applyPendingSavedPlaybackPositionSeek() in onPlaybackStateChanged to be
                // a no-op and silently discard the saved position (especially for local/offline files).
                applyPendingSavedPlaybackPositionSeek()
                mediaPlayerGateway.setPlayWhenReady(true)
            }
        } else {
            applyPendingSavedPlaybackPositionSeek()
            ensurePlayingAfterPlaybackPositionHandling()
        }

        // Reset hasCheckedPlaybackPosition to re-check playback position on video transition
        hasCheckedPlaybackPosition = false
    }

    private fun updatePlaybackStatus(handle: Long, items: List<VideoPlayerItem>) {
        if (items.isEmpty()) return
        val playingIndex = items.indexOfFirst { it.nodeHandle == handle }.takeIf { it != -1 } ?: 0
        val playingItemName =
            items.firstOrNull { it.nodeHandle == handle }?.nodeName ?: args.fileName

        val updatedItems = items.mapIndexed { index, item ->
            val newType = when {
                index == playingIndex -> MediaQueueItemType.Playing
                index < playingIndex -> MediaQueueItemType.Previous
                else -> MediaQueueItemType.Next
            }
            item.takeIf { it.type == newType } ?: item.copy(type = newType)
        }

        // The search results are a filtered copy of the queue, so they keep their own rows and
        // would otherwise go on showing the previously playing item as the one playing.
        val typesByHandle = updatedItems.associate { it.nodeHandle to it.type }

        uiState.update { state ->
            state.copy(
                items = updatedItems,
                searchedItems = state.searchedItems.map { item ->
                    val newType = typesByHandle[item.nodeHandle] ?: item.type
                    item.takeIf { it.type == newType } ?: item.copy(type = newType)
                },
                currentPlayingHandle = handle,
                currentPlayingIndex = playingIndex,
                currentPlayingItemName = playingItemName
            )
        }
    }

    private fun applyPendingSavedPlaybackPositionSeek() {
        val position = uiState.value.playbackPosition ?: return
        if (position <= 0L) return
        mediaPlayerGateway.playerSeekToPositionInMs(position)
        uiState.update { it.copy(playbackPosition = null) }
    }

    private fun ensurePlayingAfterPlaybackPositionHandling() {
        if (!mediaPlayerGateway.getPlayWhenReady() && !isPausedByUser) {
            mediaPlayerGateway.setPlayWhenReady(true)
        }
    }

    internal fun onPlaybackStateChanged(state: Int) {
        val playbackState = uiState.value.mediaPlaybackState
        when (state) {
            MEDIA_PLAYER_STATE_ENDED if playbackState == MediaPlaybackState.Playing -> {
                saveRecentlyUsedItemIfQualifies()
                // The periodic tracker cannot be relied on to catch the end of the item: at
                // playback speeds above 1x it can step over the near-completion window entirely,
                // leaving a finished item with a resume position pointing at its end.
                forceSaveVideoPlaybackInfo()
                updatePlaybackState(MediaPlaybackState.Paused)
            }

            MEDIA_PLAYER_STATE_READY -> {
                applyPendingSavedPlaybackPositionSeek()
                if (playbackState == MediaPlaybackState.Paused
                    && !mediaPlayerGateway.getPlayWhenReady()
                    && !uiState.value.isAutoReplay
                    && !uiState.value.showSubTitlesOptions
                    && !isPausedByUser
                ) {
                    mediaPlayerGateway.setPlayWhenReady(true)
                }
            }
        }
    }

    internal fun setRepeatToggleModeForPlayer(mode: RepeatToggleMode) = viewModelScope.launch {
        mediaPlayerGateway.setRepeatToggleMode(mode)
        setVideoRepeatModeUseCase(mode.ordinal)
    }

    internal fun initRepeatToggleMode() {
        viewModelScope.launch {
            runCatching { monitorVideoRepeatModeUseCase().first() }.onSuccess { mode ->
                updateRepeatToggleMode(mode)
                mediaPlayerGateway.setRepeatToggleMode(mode)
            }.onFailure { Timber.e(it) }
        }
    }

    internal fun updateRepeatToggleMode(mode: RepeatToggleMode) =
        uiState.update { it.copy(repeatToggleMode = mode) }

    internal fun saveVideoWatchedTime() {
        val watchedAt = Instant.now().toEpochMilli() / 1000
        mediaPlayerGateway.getCurrentMediaItem()?.mediaId?.toLong()?.let { handle ->
            viewModelScope.launch {
                runCatching {
                    saveVideoRecentlyWatchedUseCase(
                        handle,
                        watchedAt,
                        args.collectionId ?: 0L,
                        args.collectionTitle
                    )
                }.onFailure { Timber.e(it, "Failed to save video recently watched") }
            }
        }
    }

    internal fun pauseForBackground() {
        val wasPlaying = mediaPlayerGateway.getPlayWhenReady() && !isPausedByUser
        if (wasPlaying) {
            allowUpdatePausedByUser = false
            mediaPlayerGateway.setPlayWhenReady(false)
        }
        uiState.update {
            it.copy(
                mediaPlaybackState = MediaPlaybackState.Paused,
                isAutoReplay = wasPlaying,
            )
        }
        forceSaveVideoPlaybackInfo()
        saveRecentlyUsedItemIfQualifies()
    }

    /**
     * Pauses playback for a non-user reason (e.g. system / app policy). Clears
     * [allowUpdatePausedByUser] around the gateway pause so ExoPlayer does not treat this stop as a
     * user request, keeping [shouldResumeOnAudioFocusGain] accurate for code that resumes after
     * transient interruptions. If the player was already not playing, only UI state is set to pause.
     */
    internal fun pausePlaybackNonUserInitiated() {
        if (mediaPlayerGateway.getPlayWhenReady()) {
            allowUpdatePausedByUser = false
            mediaPlayerGateway.setPlayWhenReady(false)
        }
        updatePlaybackState(MediaPlaybackState.Paused)
    }

    internal fun onPlayWhenReadyChanged(state: MediaPlaybackState, isPausedByUser: Boolean) {
        updatePlaybackState(state)
        if (allowUpdatePausedByUser) {
            when {
                isPausedByUser -> this.isPausedByUser = true
                state == MediaPlaybackState.Playing -> this.isPausedByUser = false
                // Paused for other reasons (audio focus, remote, etc.): keep user pause intent so
                // AUDIOFOCUS_GAIN does not resume after the user explicitly tapped pause.
            }
        }
        allowUpdatePausedByUser = true
        if (state == MediaPlaybackState.Paused) {
            forceSaveVideoPlaybackInfo()
        }
        if (state == MediaPlaybackState.Playing && isTransferOverQuota) {
            handlePlayRequestedWhileOverQuota()
        }
    }

    /**
     * The player is left idle while over quota, so pressing play cannot resume on its own. Ask the
     * SDK whether the quota window has passed: if it has, prepare the stream again, otherwise warn
     * the user. Pressing play is a deliberate action, so the warning is raised every time rather
     * than only once per quota window.
     */
    private fun handlePlayRequestedWhileOverQuota() {
        viewModelScope.launch {
            val stillOverQuota = runCatching { isInTransferOverQuotaUseCase() }
                .onFailure { Timber.e(it) }
                .getOrDefault(true)
            if (stillOverQuota) {
                enterOverQuotaPausedState()
                transferOverQuotaEventQueue.emit(TransferOverQuotaSource.Streaming)
            } else {
                clearOverQuotaState()
                mediaPlayerGateway.mediaPlayerRetry(true)
            }
        }
    }

    /**
     * When `false`, the user explicitly paused and playback must not auto-resume on audio focus
     * gain until they press play.
     */
    internal fun shouldResumeOnAudioFocusGain(): Boolean = !isPausedByUser && !isTransferOverQuota

    internal fun handleAutoReplayIfPaused() {
        val shouldAutoReplay = uiState.value.mediaPlaybackState == MediaPlaybackState.Paused &&
                uiState.value.isAutoReplay &&
                !uiState.value.showSubTitlesOptions &&
                !isPausedByUser &&
                !isTransferOverQuota

        if (shouldAutoReplay) {
            updatePlaybackStateWithReplay(true)
        }
    }

    internal fun updatePlaybackState(state: MediaPlaybackState) =
        uiState.update { it.copy(mediaPlaybackState = state) }

    internal fun onPlayerError(errorCode: Int) {
        playerRetry++
        Timber.d("playerRetry: $playerRetry, errorCode: $errorCode")
        val errorType = playerErrorTypeMapper(
            errorCode = errorCode,
            isConnected = uiState.value.isConnected,
        )
        when {
            errorType == PlayerErrorType.VIDEO_NOT_RENDERED -> {
                uiState.update {
                    it.copy(
                        isVideoNotRendered = true,
                        playerErrorType = errorType
                    )
                }
            }

            // Retrying while over quota only makes the SDK raise the warning again, so stay idle
            // until the user asks for playback.
            isTransferOverQuota -> {
                enterOverQuotaPausedState()
                uiState.update { it.copy(playerErrorType = errorType) }
            }

            // FILE_NOT_SUPPORTED and max retry exceeded are unrecoverable — skip retry immediately
            errorType == PlayerErrorType.FILE_NOT_SUPPORTED
                    || playerRetry > MAX_RETRY -> {
                pausePlaybackNonUserInitiated()
                uiState.update {
                    it.copy(
                        retryFailedEvent = triggered,
                        playerErrorType = errorType
                    )
                }
            }

            playerRetry == 1 -> {
                viewModelScope.launch {
                    runCatching { checkNodeAccessibilityUseCase(NodeId(uiState.value.currentPlayingHandle)) }
                        .onFailure { exception ->
                            if (exception is BlockedMegaException) {
                                uiState.update { it.copy(blockedError = triggered) }
                                return@launch
                            }
                        }
                    pauseIfOverQuotaOrRetry(errorCode, errorType)
                }
            }

            else -> {
                viewModelScope.launch {
                    pauseIfOverQuotaOrRetry(errorCode, errorType)
                }
            }
        }
    }

    /**
     * Pauses for the over-quota window when the error is the streaming quota failure mode,
     * otherwise retries. The flag is re-checked after the suspending query: the quota monitor
     * can set it while the query is in flight, and retrying would undo the pause.
     */
    private suspend fun pauseIfOverQuotaOrRetry(errorCode: Int, errorType: PlayerErrorType) {
        if (isStreamingOverQuotaError(errorCode, isInTransferOverQuotaUseCase) ||
            isTransferOverQuota
        ) {
            enterOverQuotaPausedState()
            uiState.update { it.copy(playerErrorType = errorType) }
        } else {
            retryPlayback(errorType)
        }
    }

    /**
     * Retries straight from here rather than through a UI event: while another destination is on
     * top of the player its entry leaves composition, so an event raised here would sit unconsumed
     * and fire again the moment the player is shown, restarting playback the user had left stopped.
     *
     * @param errorType the error that triggered the retry.
     */
    private fun retryPlayback(errorType: PlayerErrorType) {
        uiState.update { it.copy(playerErrorType = errorType) }
        mediaPlayerGateway.mediaPlayerRetry(true)
    }

    internal fun onRetryConsumed() = uiState.update { it.copy(retryEvent = consumed) }

    internal fun onRetryFailedConsumed() = uiState.update { it.copy(retryFailedEvent = consumed) }

    internal fun updateSnackBarMessage(message: String?) =
        uiState.update { it.copy(snackBarMessage = message) }

    internal suspend fun isNodeComesFromIncoming(): Boolean {
        val handle = uiState.value.currentPlayingHandle
        return runCatching {
            isNodeInRubbishBinUseCase(NodeId(handle)) &&
                    isNodeInCloudDriveUseCase(handle) &&
                    isNodeInBackupsNodeUseCase(handle)
        }.getOrDefault(false)
    }

    internal fun updateIsInPipMode(isInPipMode: Boolean) =
        uiState.update { it.copy(isInPipMode = isInPipMode) }

    internal fun updateIsMoreOptionShown(value: Boolean) {
        uiState.update { it.copy(isMoreOptionShown = value) }
    }

    internal fun updateCurrentSpeedPlaybackItem(item: SpeedPlaybackItem) {
        mediaPlayerGateway.updatePlaybackSpeed(item)
        uiState.update { it.copy(currentSpeedPlayback = item) }
    }

    internal fun isMediaPlayerPlaying() =
        runCatching { mediaPlayerGateway.mediaPlayerIsPlaying() }.getOrDefault(false)

    /**
     * Capture the screenshot when video playing.
     *
     * @param captureView the view that will be captured
     * @param successCallback invoked on [ioDispatcher] after the screenshot is saved successfully.
     * Do not perform UI work here (Compose state, View updates, Snackbar, etc.); use
     * `withContext(Dispatchers.Main.immediate)` (or equivalent) inside the callback when needed.
     */
    @SuppressLint("SimpleDateFormat")
    internal fun screenshotWhenVideoPlaying(
        rootPath: String,
        captureView: View,
        successCallback: suspend (bitmap: Bitmap) -> Unit,
    ) {
        val textureView = captureView as? TextureView
        if (textureView == null || !textureView.isAvailable) {
            Timber.d("Capture screenshot error: TextureView is not available")
            return
        }
        // Using video size for the capture size to ensure the screenshot is complete.
        val (captureWidth, captureHeight) =
            uiState.value.currentPlayingVideoSize?.let { (width, height) ->
                width to height
            } ?: (captureView.width to captureView.height)
        try {
            val screenshotBitmap = createBitmap(captureWidth, captureHeight)
            val surfaceView = Surface(textureView.surfaceTexture)
            PixelCopy.request(
                surfaceView,
                Rect(0, 0, captureWidth, captureHeight),
                screenshotBitmap,
                { copyResult ->
                    if (copyResult == PixelCopy.SUCCESS) {
                        viewModelScope.launch {
                            saveBitmapByMediaStore(
                                rootPath = rootPath,
                                bitmap = screenshotBitmap,
                                successCallback = successCallback
                            )
                        }
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (e: Exception) {
            Timber.e("Capture screenshot error: ${e.message}")
        }
    }

    @SuppressLint("SimpleDateFormat")
    private suspend fun saveBitmapByMediaStore(
        rootPath: String,
        bitmap: Bitmap,
        successCallback: suspend (bitmap: Bitmap) -> Unit,
    ) = withContext(ioDispatcher) {
        val contentValues = organiseContentValues(rootPath)
        insertAndCompressBitmap(contentValues, bitmap, successCallback)
    }

    @SuppressLint("SimpleDateFormat")
    private fun organiseContentValues(rootPath: String): ContentValues {
        val screenshotFileName =
            SimpleDateFormat(DATE_FORMAT_PATTERN).format(Date(System.currentTimeMillis()))
        val screenshotFileFullName =
            "${SCREENSHOT_NAME_PREFIX}$screenshotFileName${SCREENSHOT_NAME_SUFFIX}"

        return ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, screenshotFileFullName)
            put(MediaStore.Images.Media.MIME_TYPE, MIME_TYPE_JPEG)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                val screenshotsFolderPath =
                    "${rootPath}${File.separator}${MEGA_SCREENSHOTS_FOLDER_NAME}${File.separator}"
                val fileAbsolutePath = "$screenshotsFolderPath$screenshotFileFullName"

                put(MediaStore.Images.Media.DATA, fileAbsolutePath)
            } else {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${DCIM_FOLDER_NAME}$MEGA_SCREENSHOTS_FOLDER_NAME"
                )
            }
        }
    }

    private suspend fun insertAndCompressBitmap(
        contentValues: ContentValues,
        bitmap: Bitmap,
        successCallback: suspend (bitmap: Bitmap) -> Unit,
    ) {
        val contentResolver = context.contentResolver
        contentResolver?.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?.let { uri ->
                try {
                    contentResolver.openOutputStream(uri)?.use { outputStream ->
                        bitmap.compress(
                            Bitmap.CompressFormat.JPEG,
                            QUALITY_SCREENSHOT,
                            outputStream
                        )
                    } ?: return@let
                    successCallback(bitmap)
                } catch (e: Exception) {
                    Timber.e("Bitmap is saved error: ${e.message}")
                }
            }
    }

    internal fun updatePlaybackStateWithReplay(value: Boolean) {
        if (mediaPlayerGateway.getPlayWhenReady() && !isPausedByUser) {
            allowUpdatePausedByUser = false
        }
        mediaPlayerGateway.setPlayWhenReady(value)
        uiState.update {
            it.copy(
                mediaPlaybackState = if (value) {
                    MediaPlaybackState.Playing
                } else {
                    MediaPlaybackState.Paused
                },
                isAutoReplay = !value
            )
        }
    }

    /** The index the player holds [handle] at; a queue-less launch has no row to read it from. */
    private fun playerIndexOf(handle: Long) = uiState.value.let { state ->
        state.items.firstOrNull { it.nodeHandle == handle }
            ?.playerIndex?.takeIf { it != INVALID_VALUE }
            ?: state.mediaPlaySources?.mediaItems
                ?.indexOfFirst { it.mediaId.toLongOrNull() == handle }
                ?.takeIf { it != -1 }
            ?: INVALID_VALUE
    }

    private fun currentPlayerIndex() = playerIndexOf(uiState.value.currentPlayingHandle)

    /** Seeks by the item's own [VideoPlayerItem.playerIndex], not by its place in [items]. */
    internal fun seekToByHandle(handle: Long, items: List<VideoPlayerItem> = uiState.value.items) {
        val playerIndex = items.firstOrNull { it.nodeHandle == handle }?.playerIndex ?: return
        // Bounded by what the player was given rather than by the displayed list, because an
        // item that produces no MediaItem leaves the two different lengths, and the player
        // throws IllegalSeekPositionException on an index past the end of its timeline.
        val playerItemCount = uiState.value.mediaPlaySources?.mediaItems?.size ?: items.size
        if (playerIndex in 0 until playerItemCount) {
            mediaPlayerGateway.playerSeekTo(playerIndex)
        }
    }

    internal fun swapItems(
        from: Int,
        to: Int,
        list: List<VideoPlayerItem> = uiState.value.items,
        mediaItems: List<MediaItem>? = uiState.value.mediaPlaySources?.mediaItems,
    ) {
        if (list.isEmpty() || mediaItems.isNullOrEmpty() || list.size != mediaItems.size) return
        viewModelScope.launch {
            val newItems = withContext(ioDispatcher) {
                mutex.withLock {
                    if (mediaItemsDuringChanged.isEmpty()) {
                        mediaItemsDuringChanged.addAll(mediaItems)
                    } else if (mediaItemsDuringChanged.size != list.size) {
                        mediaItemsDuringChanged.clear()
                        mediaItemsDuringChanged.addAll(mediaItems)
                    }

                    val items = list.toMutableList()
                    val indicesOfItems = list.indices
                    if (from in indicesOfItems && to in indicesOfItems &&
                        from in mediaItemsDuringChanged.indices && to in mediaItemsDuringChanged.indices
                    ) {
                        Collections.swap(items, from, to)
                        Collections.swap(mediaItemsDuringChanged, from, to)
                    }
                    // The staged order reaches the player in updateItemsAfterReorder().
                    items.renumberToPlayerOrder(mediaItemsDuringChanged)
                }
            }
            uiState.update { it.copy(items = newItems) }
        }
    }

    internal fun updateItemsAfterReorder() {
        viewModelScope.launch {
            val reorderedMediaItems = mutex.withLock {
                if (mediaItemsDuringChanged.isEmpty()) return@withLock null
                val items = mediaItemsDuringChanged.toList()
                mediaItemsDuringChanged.clear()
                items
            } ?: return@launch

            val mediaPlaySources = MediaPlaySources(
                mediaItems = reorderedMediaItems,
                newIndexForCurrentItem = currentPlayerIndex(),
                nameToDisplay = null
            )
            uiState.update { it.copy(mediaPlaySources = mediaPlaySources) }
            mediaPlayerGateway.buildPlaySources(mediaPlaySources)
        }
    }

    internal fun getCurrentPlayingPosition() =
        mediaPlayerGateway.getCurrentPlayingPosition().formatToString(durationInSecondsTextMapper)

    private fun Long.formatToString(durationInSecondsTextMapper: DurationInSecondsTextMapper) =
        durationInSecondsTextMapper(this.milliseconds)

    internal suspend fun isParticipatingInChatCall() = runCatching {
        isParticipatingInChatCallUseCase()
    }.getOrDefault(false)

    internal fun updateActionMode(actionMode: Boolean) =
        uiState.update { it.copy(isActionMode = actionMode) }

    internal fun searchWidgetStateUpdate() {
        val searchState = when (uiState.value.searchState) {
            SearchWidgetState.EXPANDED -> SearchWidgetState.COLLAPSED

            SearchWidgetState.COLLAPSED -> SearchWidgetState.EXPANDED
        }
        uiState.update { it.copy(searchState = searchState) }
        if (searchState == SearchWidgetState.EXPANDED) {
            searchQuery("")
        }
    }

    internal fun closeSearch() {
        searchQuery = ""
        uiState.update {
            it.copy(
                searchedItems = emptyList(),
                query = null,
                searchState = SearchWidgetState.COLLAPSED
            )
        }
    }

    internal fun searchQuery(queryString: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch(ioDispatcher) {
            searchQuery = queryString
            val items = uiState.value.items.filter { item ->
                item.nodeName.contains(searchQuery, true)
            }
            withContext(mainDispatcher) {
                uiState.update { it.copy(searchedItems = items, query = queryString) }
            }
        }
    }

    internal fun updateItemInSelectionState(
        index: Int,
        item: VideoPlayerItem,
        items: List<VideoPlayerItem> = uiState.value.items,
    ) {
        val isSelected = !item.isSelected
        val selectedHandles = uiState.value.selectedItemHandles.updateSelectedHandles(
            id = item.nodeHandle,
            isSelected = isSelected
        )
        val updateItems = items.updateItemSelectedState(index, isSelected)
        uiState.update {
            it.copy(
                items = updateItems,
                selectedItemHandles = selectedHandles
            )
        }
    }

    private fun List<Long>.updateSelectedHandles(
        id: Long,
        isSelected: Boolean,
    ) = toMutableList().also { handles ->
        if (isSelected) {
            handles.add(id)
        } else {
            handles.remove(id)
        }
    }

    private fun List<VideoPlayerItem>.updateItemSelectedState(
        index: Int,
        isSelected: Boolean,
    ) =
        if (index in indices) {
            toMutableList().also { list ->
                list[index] = list[index].copy(isSelected = isSelected)
            }
        } else this

    internal fun clearAllSelected(items: List<VideoPlayerItem> = uiState.value.items) {
        val updateItems = clearSelected(items)
        uiState.update {
            it.copy(
                items = updateItems,
                selectedItemHandles = emptyList()
            )
        }
    }

    private fun clearSelected(items: List<VideoPlayerItem>) =
        items.map { it.copy(isSelected = false) }

    /**
     * Renumbers [VideoPlayerItem.playerIndex] to each item's position in [mediaItems], matched on
     * the node handle.
     *
     * Call it wherever the queue is shortened or reordered: the player will hold exactly
     * [mediaItems], and a seek by row reads the index off the item. An item with no media item of
     * its own gets [INVALID_VALUE], which every caller has to answer for itself.
     */
    private fun List<VideoPlayerItem>.renumberToPlayerOrder(
        mediaItems: List<MediaItem>,
    ): List<VideoPlayerItem> {
        val playerIndexByHandle = buildMap {
            mediaItems.forEachIndexed { index, mediaItem ->
                mediaItem.mediaId.toLongOrNull()?.let { putIfAbsent(it, index) }
            }
        }
        return map { item ->
            val index = playerIndexByHandle[item.nodeHandle] ?: INVALID_VALUE
            item.takeIf { it.playerIndex == index } ?: item.copy(playerIndex = index)
        }
    }

    /**
     * The play order left after the items for [removedHandles] are dropped, with the surviving
     * items keeping the order they played in. Empty when [oldOrder] does not cover
     * [oldMediaItems] one for one, which is the player answering mid-rebuild.
     */
    internal fun derivePlayOrderAfterRemoval(
        oldOrder: List<Int>,
        oldMediaItems: List<MediaItem>,
        removedHandles: Set<Long>,
    ): List<Int> {
        if (oldOrder.size != oldMediaItems.size) return emptyList()
        var nextIndex = 0
        val newIndexByOld = IntArray(oldMediaItems.size) { INVALID_VALUE }
        oldMediaItems.forEachIndexed { index, item ->
            val handle = item.mediaId.toLongOrNull()
            if (handle == null || handle !in removedHandles) newIndexByOld[index] = nextIndex++
        }
        return oldOrder.mapNotNull { old ->
            newIndexByOld.getOrNull(old)?.takeIf { it != INVALID_VALUE }
        }
    }

    /**
     * Read before the queue is rebuilt, because the rebuild is what draws a new order. Empty
     * while shuffle is off, where the play order follows the queue and nothing has to be kept.
     */
    private fun playOrderToKeepAfterRemoval(
        oldMediaItems: List<MediaItem>,
        removedHandles: Set<Long>,
    ): List<Int> {
        if (!uiState.value.isShuffleEnabled) return emptyList()
        val oldOrder = runCatching { mediaPlayerGateway.playbackOrderIndices() }
            .onFailure { Timber.e(it, "Failed to read the play order") }
            .getOrDefault(emptyList())
        return derivePlayOrderAfterRemoval(oldOrder, oldMediaItems, removedHandles)
    }

    internal fun removeSelectedItems(
        selectedHandles: List<Long> = uiState.value.selectedItemHandles,
        items: List<VideoPlayerItem> = uiState.value.items,
        mediaItems: List<MediaItem>? = uiState.value.mediaPlaySources?.mediaItems,
        currentPlayingHandle: Long = uiState.value.currentPlayingHandle,
    ) {
        if (
            selectedHandles.isEmpty() ||
            items.isEmpty() ||
            mediaItems.isNullOrEmpty() ||
            items.size != mediaItems.size
        ) return

        val playOrderToKeep = playOrderToKeepAfterRemoval(mediaItems, selectedHandles.toSet())

        val updatedMediaItems = mediaItems.filterNot { it.mediaId.toLong() in selectedHandles }
        val updatedItems = items.filterNot { it.nodeHandle in selectedHandles }
            .renumberToPlayerOrder(updatedMediaItems)
        val newPlayingIndex =
            updatedItems.indexOfFirst { it.nodeHandle == currentPlayingHandle }
                .takeIf { it != -1 } ?: 0

        val mediaPlaySources = MediaPlaySources(
            mediaItems = updatedMediaItems,
            newIndexForCurrentItem = updatedItems.getOrNull(newPlayingIndex)
                ?.playerIndex?.takeIf { it != INVALID_VALUE }
                ?: newPlayingIndex,
            nameToDisplay = null
        )

        uiState.update {
            it.copy(
                items = updatedItems,
                currentPlayingIndex = newPlayingIndex,
                mediaPlaySources = mediaPlaySources,
                selectedItemHandles = emptyList(),
            )
        }

        mediaPlayerGateway.buildPlaySources(mediaPlaySources)
        if (playOrderToKeep.isNotEmpty()) {
            mediaPlayerGateway.setPlaybackOrderIndices(playOrderToKeep)
        }
    }

    internal fun updateFullscreen(value: Boolean) {
        uiState.update { it.copy(isFullscreen = value) }
    }

    internal fun updateLockStatus(value: Boolean) {
        Analytics.tracker.trackEvent(
            if (value) {
                LockButtonPressedEvent
            } else {
                UnlockButtonPressedEvent
            }
        )
        uiState.update { it.copy(isLocked = value) }
    }

    /**
     * The saved position to resume [handle] from.
     *
     * The flag only decides which store is read. The DataStore path is written on every tick, so
     * falling back to it while the flag is still loading always yields a current position. The
     * database write is deduplicated and is skipped for snapshots with an unknown duration, so the
     * two stores are not guaranteed to hold identical rows — only to be current enough to resume
     * from. The flag is read once at construction rather than here: this runs on the launch path,
     * and resolving it per call would put another suspension point between opening the player and
     * starting playback.
     *
     * A storage failure resolves to no saved position instead of propagating. The caller has to
     * reach its `noPlaybackPosition` callback for playback to start at all, so letting the read
     * throw would both crash the scope and leave the player stalled before the first frame.
     */
    private suspend fun savedPlaybackPosition(handle: Long): Long? = runCatching {
        if (isPlaybackFromDatabaseEnabled) {
            // The store is shared with the audio player, and local files on both sides derive
            // their handle from the same file.name.hashCode(), so a record of another media type
            // is ignored rather than resumed here.
            getMediaPlaybackInfoUseCase(handle)
                ?.takeIf { it.mediaType == MediaType.Video }
                ?.currentPosition
        } else {
            monitorPlaybackTimesUseCase().firstOrNull()?.get(handle)?.currentPosition
        }
    }.onFailure {
        if (it is CancellationException) throw it
        Timber.e(it, "Failed to read the saved playback position")
    }.getOrNull()

    private fun checkPlaybackPositionBeforePlayback(handle: Long, noPlaybackPosition: () -> Unit) {
        playbackPositionJob?.cancel()
        playbackPositionJob = viewModelScope.launch {
            val currentItemName = uiState.value.currentPlayingItemName ?: args.fileName
            val playbackPosition = savedPlaybackPosition(handle)

            if (playbackPosition != null && playbackPosition > 0) {
                uiState.update {
                    it.copy(
                        playbackPosition = playbackPosition,
                        currentPlayingItemName = currentItemName
                    )
                }
            }
            noPlaybackPosition()
        }
    }

    internal suspend fun getMatchedSubtitleFileInfo(): SubtitleFileInfo? =
        runCatching {
            getSRTSubtitleFileListUseCase().firstOrNull { subtitleFileInfo ->
                val subtitleName = subtitleFileInfo.name.substringBeforeLast(".")
                val currentPlayingItemName =
                    uiState.value.currentPlayingItemName ?: args.fileName
                val mediaItemName = currentPlayingItemName.substringBeforeLast(".")
                subtitleName == mediaItemName
            }
        }.onFailure {
            Timber.e(it)
        }.getOrNull()

    internal fun updateSubtitleSelectedStatus(
        status: SubtitleSelectedStatus,
        info: SubtitleFileInfo? = null,
    ) {
        when (status) {
            SubtitleSelectedStatus.Off -> onOffItemClicked()
            SubtitleSelectedStatus.AddSubtitleItem -> if (info == null) {
                onAddedSubtitleOptionClicked()
            } else {
                updateAddedSubtitleInfo(info)
            }

            SubtitleSelectedStatus.SelectMatchedItem -> onAutoMatchItemClicked(info)
        }
        if (!mediaPlayerGateway.getPlayWhenReady())
            mediaPlayerGateway.setPlayWhenReady(true)
    }

    private fun onOffItemClicked() {
        if (uiState.value.subtitleSelectedStatus != SubtitleSelectedStatus.Off) {
            Analytics.tracker.trackEvent(OffOptionForHideSubtitlePressedEvent)
            mediaPlayerGateway.hideSubtitle()
        }

        uiState.update {
            it.copy(
                showSubTitlesOptions = false,
                subtitleSelectedStatus = SubtitleSelectedStatus.Off
            )
        }
    }

    private fun onAddedSubtitleOptionClicked() {
        mediaPlayerGateway.showSubtitle()
        uiState.update {
            it.copy(
                showSubTitlesOptions = false,
                subtitleSelectedStatus = SubtitleSelectedStatus.AddSubtitleItem
            )
        }
    }

    private fun updateAddedSubtitleInfo(info: SubtitleFileInfo) {
        uiState.update { it.copy(showSubTitlesOptions = false) }
        viewModelScope.launch {
            val link = getSubtitleFileLocalLink(info) ?: return@launch
            addSubtitleAndUpdatePlaybackSources(link)
            uiState.update {
                it.copy(
                    addedSubtitleInfo = info,
                    matchedSubtitleInfo = null,
                    subtitleSelectedStatus = SubtitleSelectedStatus.AddSubtitleItem,
                )
            }
        }
    }

    private suspend fun getSubtitleFileLocalLink(info: SubtitleFileInfo): String? =
        runCatching { getSubtitleFileLocalLinkUseCase(info.id) }
            .onFailure { Timber.e(it, "Failed to get the subtitle file local link") }
            .getOrNull()
            .also { link ->
                if (link == null) uiState.update { it.copy(subtitleLinkFailedEvent = triggered) }
            }

    internal fun onSubtitleLinkFailedConsumed() =
        uiState.update { it.copy(subtitleLinkFailedEvent = consumed) }

    private fun addSubtitleAndUpdatePlaybackSources(url: String) {
        mediaPlayerGateway.addSubtitle(url)
        updatePlaySourcesAfterSubtitleChange(currentPlayerIndex())
    }

    private fun updatePlaySourcesAfterSubtitleChange(playerIndex: Int) {
        uiState.value.mediaPlaySources?.let { sources ->
            val newSources = MediaPlaySources(
                mediaItems = sources.mediaItems,
                newIndexForCurrentItem = playerIndex,
                nameToDisplay = null
            )
            mediaPlayerGateway.buildPlaySources(newSources)
        }
    }

    private fun onAutoMatchItemClicked(info: SubtitleFileInfo?) {
        val matchedInfo = uiState.value.matchedSubtitleInfo
        val addedInfo = uiState.value.addedSubtitleInfo
        uiState.update { it.copy(showSubTitlesOptions = false) }

        // The matched subtitle is already in the media item, so it needs no new local link.
        if (matchedInfo != null && addedInfo == null) {
            mediaPlayerGateway.showSubtitle()
            updateMatchedSubtitleInfo(info)
            return
        }
        val infoToLoad = matchedInfo ?: info ?: return
        viewModelScope.launch {
            val link = getSubtitleFileLocalLink(infoToLoad) ?: return@launch
            addSubtitleAndUpdatePlaybackSources(link)
            updateMatchedSubtitleInfo(info)
        }
    }

    private fun updateMatchedSubtitleInfo(info: SubtitleFileInfo?) {
        uiState.update {
            it.copy(
                matchedSubtitleInfo = info,
                addedSubtitleInfo = null,
                subtitleSelectedStatus = if (info == null) {
                    SubtitleSelectedStatus.Off
                } else {
                    SubtitleSelectedStatus.SelectMatchedItem
                }
            )
        }
    }

    internal fun navigateToSelectSubtitle() {
        uiState.update {
            it.copy(
                showSubTitlesOptions = false,
                navigateToSelectSubtitleScreen = true,
            )
        }
    }

    internal fun updateNavigateToSelectSubtitle(value: Boolean) {
        uiState.update { it.copy(navigateToSelectSubtitleScreen = value) }
    }

    internal fun updateShowSubtitleDialog(value: Boolean) {
        if (value) {
            wasPlayingBeforeSubtitleDialog = mediaPlayerGateway.getPlayWhenReady()
            mediaPlayerGateway.setPlayWhenReady(false)
        } else {
            if (wasPlayingBeforeSubtitleDialog) {
                mediaPlayerGateway.setPlayWhenReady(true)
            }
            wasPlayingBeforeSubtitleDialog = false
        }
        uiState.update { it.copy(showSubTitlesOptions = value) }
    }

    internal fun isShowSubtitleIcon() = args.adapterType != OFFLINE_ADAPTER

    internal fun clearSubtitleInfo(handle: Long) {
        // An auto-matched subtitle sets matchedSubtitleInfo and leaves addedSubtitleInfo null.
        if (uiState.value.addedSubtitleInfo != null || uiState.value.matchedSubtitleInfo != null) {
            uiState.update {
                it.copy(
                    matchedSubtitleInfo = null,
                    addedSubtitleInfo = null,
                    subtitleSelectedStatus = SubtitleSelectedStatus.Off
                )
            }
            updatePlaySourcesAfterSubtitleChange(playerIndexOf(handle))
        }
    }

    internal fun onBlockedErrorConsumed() = uiState.update { it.copy(blockedError = consumed) }

    /**
     * Removes the blocked/inaccessible item from the playlist and navigates to the next
     * available video. If the blocked item was the last in the playlist, navigates to the
     * previous item instead. Returns `true` when another video is available and playback
     * continues; `false` when the playlist is empty after removal (caller should close the player).
     */
    internal fun removeBlockedItemAndNavigate(
        currentHandle: Long = uiState.value.currentPlayingHandle,
        items: List<VideoPlayerItem> = uiState.value.items,
        mediaItems: List<MediaItem>? = uiState.value.mediaPlaySources?.mediaItems,
    ): Boolean {
        if (items.isEmpty() || mediaItems.isNullOrEmpty() || items.size != mediaItems.size) return false

        val currentIndex = items.indexOfFirst { it.nodeHandle == currentHandle }
        if (currentIndex == -1) return false

        val playOrderToKeep = playOrderToKeepAfterRemoval(mediaItems, setOf(currentHandle))

        // MediaItem.mediaId is the string representation of the node handle
        val updatedMediaItems = mediaItems.filterNot { it.mediaId.toLongOrNull() == currentHandle }
        val updatedItems = items.filterNot { it.nodeHandle == currentHandle }
            .renumberToPlayerOrder(updatedMediaItems)

        if (updatedItems.isEmpty()) return false

        // Play the next item if available, otherwise fall back to the previous one.
        val newPlayingIndex = minOf(currentIndex, updatedItems.size - 1)

        val targetName = updatedItems[newPlayingIndex].nodeName

        val mediaPlaySources = MediaPlaySources(
            mediaItems = updatedMediaItems,
            // INVALID_VALUE forces setMediaSources() — a full playlist replacement.
            // The newIndexForCurrentItem != INVALID_VALUE path keeps the current
            // (blocked) item in ExoPlayer and wraps items around it, which is wrong here.
            newIndexForCurrentItem = INVALID_VALUE,
            nameToDisplay = targetName,
        )

        uiState.update {
            it.copy(
                items = updatedItems,
                currentPlayingIndex = newPlayingIndex,
                currentPlayingHandle = updatedItems[newPlayingIndex].nodeHandle,
                mediaPlaySources = mediaPlaySources,
            )
        }

        runCatching {
            mediaPlayerGateway.buildPlaySources(mediaPlaySources)
            if (playOrderToKeep.isNotEmpty()) {
                mediaPlayerGateway.setPlaybackOrderIndices(playOrderToKeep)
            }
            seekToByHandle(updatedItems[newPlayingIndex].nodeHandle, updatedItems)
            with(mediaPlayerGateway) {
                setPlayWhenReady(!isPausedByUser && !uiState.value.showSubTitlesOptions)
                playerPrepare()
            }
            uiState.update { it.copy(currentPlayingItemName = targetName) }
        }.onFailure {
            Timber.e(it, "Failed to start playback after removing blocked item")
        }
        return true
    }

    companion object {
        private const val MEDIA_PLAYER_STATE_ENDED = 4
        private const val MEDIA_PLAYER_STATE_READY = 3

        // Matches the size the play queue itself needs, so shuffle is never applied to a queue
        // the user cannot open.
        private const val MINIMUM_SHUFFLE_QUEUE_SIZE = 3

        // Concurrency cap for resolving playback URIs while building the play queue —
        // high enough to collapse minutes into seconds on 1000+ item queues, low enough
        // not to saturate disk I/O and the SDK with parallel requests. Measured on a
        // Samsung Galaxy S21 (Android 15) with a ~2600-video queue: 16 and 32 both land
        // at ~22-26s (the SDK's internal request serialization is the floor), so higher
        // values add pressure without gain.
        private const val BUILD_PLAYBACK_SOURCES_CONCURRENCY = 16

        // Measured on device: a queue build at the unrestricted 16 held a peak of 15 observers
        // inside MediaProvider, against a 2-observer idle baseline; at 4 the peak drops to 6.
        // Low enough to stay orders of magnitude below the per-process binder limit, high enough
        // that the lookups still overlap.
        private const val LOCAL_PATH_LOOKUP_CONCURRENCY = 4

        private const val MAX_RETRY = 6

        private const val MEGA_SCREENSHOTS_FOLDER_NAME = "MEGA Screenshots/"
        private const val DCIM_FOLDER_NAME = "DCIM/"
        private const val MIME_TYPE_JPEG = "image/jpeg"
        private const val QUALITY_SCREENSHOT = 100
        private const val DATE_FORMAT_PATTERN = "yyyyMMdd-HHmmss"
        private const val SCREENSHOT_NAME_PREFIX = "Screenshot_"
        private const val SCREENSHOT_NAME_SUFFIX = ".jpg"
    }

    @AssistedFactory
    interface Factory {
        fun create(args: Args): VideoPlayerViewModelV2
    }

    data class Args(
        val fileLinkUrl: String?,
        val localFilePath: String?,
        val adapterType: Int,
        val handle: Long,
        val fileName: String,
        val collectionTitle: String?,
        val collectionId: Long?,
        val chatId: Long?,
        val msgId: Long?,
        val serializedData: String?,
    )
}

