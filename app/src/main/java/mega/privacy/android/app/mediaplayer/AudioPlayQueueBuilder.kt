package mega.privacy.android.app.mediaplayer

import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import mega.privacy.android.app.mediaplayer.model.AudioPlayQueueParams
import mega.privacy.android.app.mediaplayer.model.MediaPlaySources
import mega.privacy.android.app.utils.Constants.CONTACT_FILE_ADAPTER
import mega.privacy.android.app.utils.Constants.FOLDER_LINK_ADAPTER
import mega.privacy.android.app.utils.Constants.OFFLINE_ADAPTER
import mega.privacy.android.app.utils.Constants.RECENTS_ADAPTER
import mega.privacy.android.app.utils.Constants.RECENTS_BUCKET_ADAPTER
import mega.privacy.android.app.utils.Constants.SEARCH_BY_ADAPTER
import mega.privacy.android.app.utils.Constants.ZIP_ADAPTER
import mega.privacy.android.app.utils.FileUtil.isFileAvailable
import mega.privacy.android.data.model.MimeTypeList
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.account.business.BusinessAccountStatus
import mega.privacy.android.domain.entity.node.TypedAudioNode
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.usecase.GetBusinessStatusUseCase
import mega.privacy.android.domain.usecase.GetLocalFilePathUseCase
import mega.privacy.android.domain.usecase.GetLocalFolderLinkFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetLocalFolderLinkFromMegaApiUseCase
import mega.privacy.android.domain.usecase.GetLocalLinkFromMegaApiUseCase
import mega.privacy.android.domain.usecase.GetOfflineNodesByParentIdUseCase
import mega.privacy.android.domain.usecase.GetParentNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.GetRootNodeUseCase
import mega.privacy.android.domain.usecase.GetRubbishNodeUseCase
import mega.privacy.android.domain.usecase.HasCredentialsUseCase
import mega.privacy.android.domain.usecase.account.MonitorAccountDetailUseCase
import mega.privacy.android.domain.usecase.file.GetFingerprintUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiFolderHttpServerIsRunningUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiFolderHttpServerStartUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerIsRunningUseCase
import mega.privacy.android.domain.usecase.mediaplayer.MegaApiHttpServerStartUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodeByHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesByEmailUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesByHandlesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesByParentHandleUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesFromInSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesFromOutSharesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesFromPublicLinksUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudioNodesUseCase
import mega.privacy.android.domain.usecase.mediaplayer.audioplayer.GetAudiosByParentHandleFromMegaApiFolderUseCase
import mega.privacy.android.domain.usecase.node.backup.GetBackupsNodeUseCase
import mega.privacy.android.domain.usecase.setting.MonitorShowHiddenItemsUseCase
import mega.privacy.android.domain.usecase.transfers.downloads.GetDownloadLocationOrDefaultUseCase
import mega.privacy.android.feature.mediaplayer.data.mapper.AudioNodeToMediaItemMapper
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.AUDIO_BROWSE_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.BACKUPS_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.FAVOURITES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.FILE_BROWSER_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.INCOMING_SHARES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.LINKS_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.OUTGOING_SHARES_ADAPTER
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt.RUBBISH_BIN_ADAPTER
import nz.mega.sdk.MegaApiJava.INVALID_HANDLE
import timber.log.Timber
import java.io.File
import javax.inject.Inject

/**
 * Builds the audio play queue for the V2 audio player.
 *
 * Emits two [MediaPlaySources] in sequence:
 * 1. An immediate single-item list containing only the requested track so ExoPlayer can start
 *    without waiting for the full play queue fetch.
 * 2. The complete sibling play queue (if [AudioPlayQueueParams.isPlayQueue] is true), resolved
 *    from the appropriate node source with streaming-server setup.
 *
 * The [serverStarted][MediaPlaySources.serverStarted] flag on the second emission tells the
 * caller whether the HTTP streaming server was started and must be stopped on player destroy.
 */
class AudioPlayQueueBuilder @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val megaApiHttpServerIsRunningUseCase: MegaApiHttpServerIsRunningUseCase,
    private val megaApiHttpServerStartUseCase: MegaApiHttpServerStartUseCase,
    private val megaApiFolderHttpServerIsRunningUseCase: MegaApiFolderHttpServerIsRunningUseCase,
    private val megaApiFolderHttpServerStartUseCase: MegaApiFolderHttpServerStartUseCase,
    private val getLocalFilePathUseCase: GetLocalFilePathUseCase,
    private val getLocalLinkFromMegaApiUseCase: GetLocalLinkFromMegaApiUseCase,
    private val getLocalFolderLinkFromMegaApiUseCase: GetLocalFolderLinkFromMegaApiUseCase,
    private val getLocalFolderLinkFromMegaApiFolderUseCase: GetLocalFolderLinkFromMegaApiFolderUseCase,
    private val getAudioNodeByHandleUseCase: GetAudioNodeByHandleUseCase,
    private val getAudioNodesUseCase: GetAudioNodesUseCase,
    private val getAudioNodesByParentHandleUseCase: GetAudioNodesByParentHandleUseCase,
    private val getAudioNodesByHandlesUseCase: GetAudioNodesByHandlesUseCase,
    private val getAudioNodesByEmailUseCase: GetAudioNodesByEmailUseCase,
    private val getAudioNodesFromPublicLinksUseCase: GetAudioNodesFromPublicLinksUseCase,
    private val getAudioNodesFromInSharesUseCase: GetAudioNodesFromInSharesUseCase,
    private val getAudioNodesFromOutSharesUseCase: GetAudioNodesFromOutSharesUseCase,
    private val getAudiosByParentHandleFromMegaApiFolderUseCase: GetAudiosByParentHandleFromMegaApiFolderUseCase,
    private val getOfflineNodesByParentIdUseCase: GetOfflineNodesByParentIdUseCase,
    private val getRootNodeUseCase: GetRootNodeUseCase,
    private val getRubbishNodeUseCase: GetRubbishNodeUseCase,
    private val getBackupsNodeUseCase: GetBackupsNodeUseCase,
    private val getRootNodeFromMegaApiFolderUseCase: GetRootNodeFromMegaApiFolderUseCase,
    private val getParentNodeFromMegaApiFolderUseCase: GetParentNodeFromMegaApiFolderUseCase,
    private val hasCredentialsUseCase: HasCredentialsUseCase,
    private val getFingerprintUseCase: GetFingerprintUseCase,
    private val monitorShowHiddenItemsUseCase: MonitorShowHiddenItemsUseCase,
    private val monitorAccountDetailUseCase: MonitorAccountDetailUseCase,
    private val getBusinessStatusUseCase: GetBusinessStatusUseCase,
    private val audioNodeToMediaItemMapper: AudioNodeToMediaItemMapper,
    private val getDownloadLocationOrDefaultUseCase: GetDownloadLocationOrDefaultUseCase,
) {

    /**
     * Build the play queue for [params].
     *
     * Emits a fast single-item [MediaPlaySources] immediately, then (if
     * [AudioPlayQueueParams.isPlayQueue]) emits the full sibling list after all I/O completes.
     * Both emissions run on [IoDispatcher].
     */
    operator fun invoke(params: AudioPlayQueueParams): Flow<MediaPlaySources> = flow {
        val type = params.adapterType
        val handle = params.handle
        val fileName = params.fileName

        // First emit: single item for fast ExoPlayer start.
        val firstUri = if (type == FOLDER_LINK_ADAPTER) {
            val linkHandle = handle ?: return@flow
            if (isMegaApiFolder(type)) {
                getLocalFolderLinkFromMegaApiFolderUseCase(linkHandle)
            } else {
                getLocalFolderLinkFromMegaApiUseCase(linkHandle)
            }?.toUri()
        } else {
            params.uri
        } ?: return@flow

        val firstMediaItem = audioNodeToMediaItemMapper(handle, firstUri, fileName)
        emit(
            MediaPlaySources(
                mediaItems = listOf(firstMediaItem),
                newIndexForCurrentItem = 0,
                nameToDisplay = fileName,
            )
        )

        if (!params.isPlayQueue) return@flow

        emitFullPlayQueue(params, firstMediaItem)
    }.flowOn(ioDispatcher)

    /**
     * Build only the full play queue, without the fast single-item first emission.
     *
     * Used for rebuilds around an item that is already playing (e.g. after the hidden-nodes
     * filter changes), where the caller diffs the emitted queue against the current timeline
     * instead of resetting the player.
     *
     * Unlike [invoke], a queue that filtering emptied is emitted as an empty [MediaPlaySources]:
     * the caller must react to it (stop playback) rather than keep playing hidden content.
     * Sources that cannot build a sibling queue at all, and fetch failures, emit nothing.
     */
    fun buildFullQueue(params: AudioPlayQueueParams): Flow<MediaPlaySources> = flow {
        emitFullPlayQueue(params, firstMediaItem = null)
    }.flowOn(ioDispatcher)

    private suspend fun FlowCollector<MediaPlaySources>.emitFullPlayQueue(
        params: AudioPlayQueueParams,
        firstMediaItem: MediaItem?,
    ) {
        val type = params.adapterType

        // Setup streaming server for adapters that require it.
        val serverStarted = if (type != OFFLINE_ADAPTER && type != ZIP_ADAPTER) {
            setupStreamingServer(type)
        } else {
            false
        }

        // Read hidden-node filter state once at invoke time.
        val showHiddenItems = monitorShowHiddenItemsUseCase().first()
        val accountDetail = monitorAccountDetailUseCase().first()
        val accountType = accountDetail.levelDetail?.accountType
        val isPaidAccount = accountType?.isPaid == true
        val isBusinessExpired = if (accountType?.isBusinessAccount == true) {
            runCatching { getBusinessStatusUseCase() }.getOrNull() == BusinessAccountStatus.Expired
        } else {
            false
        }

        val fullQueue = buildFullPlayQueue(
            params = params,
            type = type,
            showHiddenItems = showHiddenItems,
            isPaidAccount = isPaidAccount,
            isBusinessExpired = isBusinessExpired,
        ) ?: return
        val (rawMediaItems, currentIndex) = fullQueue

        if (rawMediaItems.isEmpty()) {
            // Filtering emptied a queue this source did build. Only the full-queue rebuild path
            // announces that: the caller must stop playback instead of keeping hidden content
            // playing. The launch path keeps its fast-start item and emits nothing extra.
            if (firstMediaItem == null) {
                emit(
                    MediaPlaySources(
                        mediaItems = emptyList(),
                        newIndexForCurrentItem = 0,
                        nameToDisplay = null,
                        serverStarted = serverStarted,
                    )
                )
            }
            return
        }

        // Reuse the first-emit item for the current track so its UUID stays consistent
        // across both emissions. applyMediaSources checks mediaId equality to decide whether
        // to expand the queue with addMediaItems (no interruption) or reset with setMediaItems
        // (causes re-buffer). A mismatched UUID would always trigger the reset path.
        val mediaItems: List<MediaItem>
        val newIndexForCurrentItem: Int
        when {
            firstMediaItem == null -> {
                mediaItems = rawMediaItems
                newIndexForCurrentItem = currentIndex ?: 0
            }

            currentIndex != null -> {
                mediaItems = rawMediaItems.toMutableList().also { list ->
                    list[currentIndex] = firstMediaItem.withDurationFrom(list[currentIndex])
                }
                newIndexForCurrentItem = currentIndex
            }

            else -> {
                // The tapped track is already playing but is not among the siblings this source
                // returned (filtered out, or its stream URL failed to resolve). Keep it at the
                // head of the queue rather than overwriting the first sibling with it.
                mediaItems = listOf(firstMediaItem) + rawMediaItems
                newIndexForCurrentItem = 0
            }
        }
        emit(
            MediaPlaySources(
                mediaItems = mediaItems,
                newIndexForCurrentItem = newIndexForCurrentItem,
                nameToDisplay = null,
                serverStarted = serverStarted,
            )
        )
    }

    /**
     * Resolves the full sibling queue for [params], or null when this source cannot build one
     * (single-item sources like chat/file links, missing inputs, or a fetch failure). A non-null
     * empty list means the source did build a queue and filtering removed every item. The index
     * is that of [AudioPlayQueueParams.handle] within the built list, or null when the requested
     * track is not part of it.
     */
    private suspend fun buildFullPlayQueue(
        params: AudioPlayQueueParams,
        type: Int,
        showHiddenItems: Boolean,
        isPaidAccount: Boolean,
        isBusinessExpired: Boolean,
    ): Pair<List<MediaItem>, Int?>? = when (type) {
        OFFLINE_ADAPTER -> buildFromOfflineNodes(params.offlineParentId, params.handle)

        AUDIO_BROWSE_ADAPTER -> buildFromTypedNodes(
            type = type,
            nodes = getAudioNodesUseCase(params.sortOrder),
            handle = params.handle,
            showHiddenItems = showHiddenItems,
            isPaidAccount = isPaidAccount,
            isBusinessExpired = isBusinessExpired,
        )

        FILE_BROWSER_ADAPTER,
        RUBBISH_BIN_ADAPTER,
        BACKUPS_ADAPTER,
        LINKS_ADAPTER,
        INCOMING_SHARES_ADAPTER,
        OUTGOING_SHARES_ADAPTER,
        CONTACT_FILE_ADAPTER,
        FAVOURITES_ADAPTER,
            -> buildFromBrowseAdapter(
            params = params,
            type = type,
            showHiddenItems = showHiddenItems,
            isPaidAccount = isPaidAccount,
            isBusinessExpired = isBusinessExpired,
        )

        RECENTS_ADAPTER, RECENTS_BUCKET_ADAPTER -> {
            val handles = params.handles ?: return null
            buildFromTypedNodes(
                type = type,
                nodes = getAudioNodesByHandlesUseCase(handles),
                handle = params.handle,
                showHiddenItems = showHiddenItems,
                isPaidAccount = isPaidAccount,
                isBusinessExpired = isBusinessExpired,
            )
        }

        FOLDER_LINK_ADAPTER -> buildFromFolderLink(params)

        ZIP_ADAPTER -> buildFromZipFiles(params.zipPath, params.handle)

        SEARCH_BY_ADAPTER -> {
            val searchHandles = params.searchHandles ?: return null
            buildFromTypedNodes(
                type = type,
                nodes = getAudioNodesByHandlesUseCase(searchHandles),
                handle = params.handle,
                showHiddenItems = showHiddenItems,
                isPaidAccount = isPaidAccount,
                isBusinessExpired = isBusinessExpired,
            )
        }

        else -> null
    }

    private suspend fun buildFromOfflineNodes(
        parentId: Int,
        firstPlayHandle: Long?,
    ): Pair<List<MediaItem>, Int?>? = runCatching {
        val list = getOfflineNodesByParentIdUseCase(parentId)
        val mediaItems = mutableListOf<MediaItem>()
        var firstPlayIndex: Int? = null

        list.filter { it.fileTypeInfo is AudioFileTypeInfo && it.fileTypeInfo?.isSupported == true }
            .forEach { item ->
                // The index must track the built list, not the source list: an item that fails
                // to resolve is skipped, which would otherwise shift every later index.
                runCatching { item.absolutePath.toUri() }.onSuccess { uri ->
                    if (item.handle.toLong() == firstPlayHandle) firstPlayIndex = mediaItems.size
                    mediaItems.add(
                        audioNodeToMediaItemMapper(
                            handle = item.handle.toLong(),
                            uri = uri,
                            displayName = item.name,
                            durationMs = (item.fileTypeInfo as? AudioFileTypeInfo)
                                ?.duration
                                ?.inWholeMilliseconds
                                ?.takeIf { it > 0 },
                        )
                    )
                }
            }

        mediaItems to firstPlayIndex
    }.getOrElse { e ->
        Timber.e(e, "Failed to build offline play queue")
        null
    }

    private suspend fun buildFromBrowseAdapter(
        params: AudioPlayQueueParams,
        type: Int,
        showHiddenItems: Boolean,
        isPaidAccount: Boolean,
        isBusinessExpired: Boolean,
    ): Pair<List<MediaItem>, Int?>? {
        val parentHandle = params.parentHandle
        val order = params.sortOrder

        val nodes = when (type) {
            LINKS_ADAPTER if parentHandle == INVALID_HANDLE ->
                getAudioNodesFromPublicLinksUseCase(order)

            INCOMING_SHARES_ADAPTER if parentHandle == INVALID_HANDLE ->
                getAudioNodesFromInSharesUseCase(order)

            OUTGOING_SHARES_ADAPTER if parentHandle == INVALID_HANDLE ->
                getAudioNodesFromOutSharesUseCase(lastHandle = INVALID_HANDLE, order = order)

            CONTACT_FILE_ADAPTER if parentHandle == INVALID_HANDLE ->
                params.contactEmail?.let { getAudioNodesByEmailUseCase(it) }

            else -> {
                val parent = if (parentHandle == INVALID_HANDLE) {
                    when (type) {
                        RUBBISH_BIN_ADAPTER -> getRubbishNodeUseCase()
                        BACKUPS_ADAPTER -> getBackupsNodeUseCase()
                        else -> getRootNodeUseCase()
                    }
                } else {
                    getAudioNodeByHandleUseCase(parentHandle)
                }
                parent?.let {
                    getAudioNodesByParentHandleUseCase(
                        parentHandle = it.id.longValue,
                        order = order,
                    )
                }
            }
        } ?: return null

        return buildFromTypedNodes(
            type = type,
            nodes = nodes,
            handle = params.handle,
            showHiddenItems = showHiddenItems,
            isPaidAccount = isPaidAccount,
            isBusinessExpired = isBusinessExpired,
        )
    }

    private suspend fun buildFromFolderLink(
        params: AudioPlayQueueParams,
    ): Pair<List<MediaItem>, Int?>? {
        val parentHandle = params.parentHandle
        val parent = if (parentHandle == INVALID_HANDLE) {
            getRootNodeFromMegaApiFolderUseCase()
        } else {
            getParentNodeFromMegaApiFolderUseCase(parentHandle)
        } ?: return null

        val children = getAudiosByParentHandleFromMegaApiFolderUseCase(
            parentHandle = parent.id.longValue,
            order = params.sortOrder,
        )
        // Folder-link nodes are not subject to hidden-node filtering.
        return buildFromTypedNodes(
            type = params.adapterType,
            nodes = children,
            handle = params.handle,
            showHiddenItems = false,
            isPaidAccount = false,
            isBusinessExpired = false,
        )
    }

    private fun buildFromZipFiles(
        zipPath: String?,
        firstPlayHandle: Long?,
    ): Pair<List<MediaItem>, Int?>? {
        zipPath ?: return null
        val files = File(zipPath).parentFile?.listFiles()
            ?: return null

        val mediaItems = mutableListOf<MediaItem>()
        var firstPlayIndex: Int? = null

        files.filter { it.isFile && isAudioFile(it.name) }
            .forEachIndexed { index, file ->
                val hashHandle = file.name.hashCode().toLong()
                if (hashHandle == firstPlayHandle) firstPlayIndex = index
                mediaItems.add(
                    audioNodeToMediaItemMapper(
                        handle = hashHandle,
                        uri = file.toUri(),
                        displayName = file.name,
                    )
                )
            }

        return mediaItems to firstPlayIndex
    }

    private suspend fun buildFromTypedNodes(
        type: Int,
        nodes: List<TypedAudioNode>,
        handle: Long?,
        showHiddenItems: Boolean,
        isPaidAccount: Boolean,
        isBusinessExpired: Boolean,
    ): Pair<List<MediaItem>, Int?> {
        val mediaItems = mutableListOf<MediaItem>()
        var firstPlayIndex: Int? = null

        filterNonSensitiveNodes(nodes, showHiddenItems, isPaidAccount, isBusinessExpired)
            .filterTakeDownNodes()
            .forEach { node ->
                val localPath = getLocalFilePathUseCase(node)
                val mediaItem = if (localPath != null && isLocalFile(node, localPath)) {
                    audioNodeToMediaItemMapper(node, File(localPath).toUri())
                } else {
                    val url = if (type == FOLDER_LINK_ADAPTER) {
                        if (isMegaApiFolder(type)) {
                            getLocalFolderLinkFromMegaApiFolderUseCase(node.id.longValue)
                        } else {
                            getLocalFolderLinkFromMegaApiUseCase(node.id.longValue)
                        }
                    } else {
                        getLocalLinkFromMegaApiUseCase(node.id.longValue)
                    } ?: return@forEach
                    audioNodeToMediaItemMapper(node, url.toUri())
                }

                // The index must track the built list, not the node list: a node whose stream
                // URL cannot be resolved is skipped, which would otherwise shift every later index.
                if (node.id.longValue == handle) firstPlayIndex = mediaItems.size
                mediaItems.add(mediaItem)
            }

        return mediaItems to firstPlayIndex
    }

    private suspend fun isMegaApiFolder(type: Int): Boolean =
        type == FOLDER_LINK_ADAPTER && !hasCredentialsUseCase()

    private suspend fun setupStreamingServer(type: Int): Boolean =
        if (isMegaApiFolder(type)) {
            if (megaApiFolderHttpServerIsRunningUseCase() != 0) false
            else {
                megaApiFolderHttpServerStartUseCase()
                true
            }
        } else {
            if (megaApiHttpServerIsRunningUseCase() != 0) false
            else {
                megaApiHttpServerStartUseCase()
                true
            }
        }

    private suspend fun isLocalFile(node: TypedFileNode, localPath: String): Boolean {
        if (isOnMegaDownloads(node)) return true
        val fingerprint = node.fingerprint ?: return false
        return runCatching { fingerprint == getFingerprintUseCase(localPath) }.getOrDefault(false)
    }

    private suspend fun isOnMegaDownloads(node: TypedFileNode): Boolean =
        File(getDownloadLocationOrDefaultUseCase(), node.name).let { file ->
            isFileAvailable(file) && file.length() == node.size
        }

    private fun filterNonSensitiveNodes(
        nodes: List<TypedAudioNode>,
        showHiddenItems: Boolean,
        isPaidAccount: Boolean,
        isBusinessExpired: Boolean,
    ): List<TypedAudioNode> =
        if (showHiddenItems || !isPaidAccount || isBusinessExpired) {
            nodes
        } else {
            nodes.filter { !it.isMarkedSensitive && !it.isSensitiveInherited }
        }

    private fun List<TypedAudioNode>.filterTakeDownNodes(): List<TypedAudioNode> =
        filter { !it.isTakenDown }

    @Suppress("DEPRECATION")
    private fun isAudioFile(name: String): Boolean =
        MimeTypeList.typeForName(name).let { mime -> mime.isAudio && !mime.isAudioNotSupported }

    /**
     * Copies the track length of [resolved] onto this item.
     *
     * The first-emit item is built from the launch parameters, which carry no length, and it
     * replaces the resolved item at the tapped position so that the media id stays stable. Without
     * this the tapped track would be the one item in the queue with no length, because the player
     * reports a length only for the item it is decoding.
     */
    private fun MediaItem.withDurationFrom(resolved: MediaItem): MediaItem {
        val durationMs = resolved.mediaMetadata.durationMs ?: return this
        return buildUpon()
            .setMediaMetadata(mediaMetadata.buildUpon().setDurationMs(durationMs).build())
            .build()
    }
}
