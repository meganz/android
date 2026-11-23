package mega.privacy.android.data.repository

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import mega.privacy.android.data.extensions.getRequestListener
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.api.MegaApiFolderGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.gateway.preferences.AppPreferencesGateway
import mega.privacy.android.data.gateway.preferences.MediaPlayerPreferencesGateway
import mega.privacy.android.data.mapper.SortOrderIntMapper
import mega.privacy.android.data.mapper.audios.TypedAudioNodeMapper
import mega.privacy.android.data.mapper.mediaplayer.RepeatToggleModeMapper
import mega.privacy.android.data.mapper.mediaplayer.SubtitleFileInfoMapper
import mega.privacy.android.data.mapper.node.FileNodeMapper
import mega.privacy.android.data.mapper.search.MegaSearchFilterMapper
import mega.privacy.android.data.mapper.videos.TypedVideoNodeMapper
import mega.privacy.android.data.model.MimeTypeList
import mega.privacy.android.data.repository.files.LocalNodeFileFinder
import mega.privacy.android.domain.entity.Offline
import mega.privacy.android.domain.entity.SortOrder
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackInfo
import mega.privacy.android.domain.entity.mediaplayer.MediaPlaybackSpeed
import mega.privacy.android.domain.entity.mediaplayer.MediaType
import mega.privacy.android.domain.entity.mediaplayer.PlaybackInformation
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedAudioNode
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedVideoNode
import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchTarget
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.MediaPlayerRepository
import nz.mega.sdk.MegaNode
import nz.mega.sdk.MegaUser
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Implementation of MediaPlayerRepository
 */
internal class DefaultMediaPlayerRepository @Inject constructor(
    private val megaApi: MegaApiGateway,
    private val megaApiFolder: MegaApiFolderGateway,
    private val megaLocalRoomGateway: MegaLocalRoomGateway,
    private val fileNodeMapper: FileNodeMapper,
    private val typedAudioNodeMapper: TypedAudioNodeMapper,
    private val typedVideoNodeMapper: TypedVideoNodeMapper,
    private val localNodeFileFinder: LocalNodeFileFinder,
    private val sortOrderIntMapper: SortOrderIntMapper,
    private val appPreferencesGateway: AppPreferencesGateway,
    private val subtitleFileInfoMapper: SubtitleFileInfoMapper,
    private val mediaPlayerPreferencesGateway: MediaPlayerPreferencesGateway,
    private val repeatToggleModeMapper: RepeatToggleModeMapper,
    private val searchFilterMapper: MegaSearchFilterMapper,
    private val cancelTokenProvider: CancelTokenProvider,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : MediaPlayerRepository {

    // Written from the player's ticker on the main thread and serialised from the application
    // scope's background threads, so it must tolerate concurrent access. The declared type stays
    // MutableMap so kotlinx serialization still resolves a Map serializer for it.
    private val playbackInfoMap: MutableMap<Long, PlaybackInformation> = ConcurrentHashMap()
    private var latestAudioPlaybackInfo: MediaPlaybackInfo? = null

    override suspend fun getAudioNodes(order: SortOrder): List<TypedAudioNode> =
        getMegaNodeByCategory(
            searchCategory = SearchCategory.AUDIO,
            order = order
        ).mapNotNull { megaNode ->
            convertToTypedAudioNode(megaNode)
        }


    override suspend fun getVideoNodes(order: SortOrder): List<TypedVideoNode> =
        getMegaNodeByCategory(
            searchCategory = SearchCategory.VIDEO,
            order = order
        ).mapNotNull { megaNode ->
            convertToTypedVideoNode(megaNode)
        }


    override suspend fun getThumbnailFromMegaApi(nodeHandle: Long, path: String): Long? =
        withContext(ioDispatcher) {
            megaApi.getMegaNodeByHandle(nodeHandle)?.let { node ->
                suspendCancellableCoroutine { continuation ->
                    val listener =
                        continuation.getRequestListener("getThumbnailFromMegaApi") { it.nodeHandle }
                    megaApi.getThumbnail(node = node, thumbnailFilePath = path, listener = listener)
                }
            }
        }

    override suspend fun getThumbnailFromMegaApiFolder(nodeHandle: Long, path: String): Long? =
        withContext(ioDispatcher) {
            megaApi.getMegaNodeByHandle(nodeHandle)?.let { node ->
                suspendCancellableCoroutine { continuation ->
                    val listener =
                        continuation.getRequestListener("getThumbnailFromMegaApiFolder") { it.nodeHandle }
                    megaApiFolder.getThumbnail(
                        node = node,
                        thumbnailFilePath = path,
                        listener = listener
                    )
                }
            }
        }

    override suspend fun getAudioNodesByParentHandle(
        parentHandle: Long,
        order: SortOrder,
    ): List<TypedAudioNode> = withContext(ioDispatcher) {
        getMegaNodeByCategory(
            parentId = NodeId(parentHandle),
            searchCategory = SearchCategory.AUDIO,
            order = order,
            recursive = false
        ).mapNotNull { megaNode ->
            convertToTypedAudioNode(megaNode)
        }
    }

    override suspend fun getVideoNodesByParentHandle(
        parentHandle: Long,
        order: SortOrder,
    ): List<TypedVideoNode> = withContext(ioDispatcher) {
        getMegaNodeByCategory(
            parentId = NodeId(parentHandle),
            searchCategory = SearchCategory.VIDEO,
            order = order,
            recursive = false
        ).mapNotNull { megaNode ->
            convertToTypedVideoNode(megaNode)
        }
    }

    override suspend fun getAudiosByParentHandleFromMegaApiFolder(
        parentHandle: Long,
        order: SortOrder,
    ): List<TypedAudioNode> = withContext(ioDispatcher) {
        getMegaNodeByCategoryFromFolderLink(
            parentId = NodeId(parentHandle),
            searchCategory = SearchCategory.AUDIO,
            order = order,
            recursive = false
        ).mapNotNull { megaNode ->
            convertToTypedAudioNode(megaNode)
        }
    }

    override suspend fun getVideosByParentHandleFromMegaApiFolder(
        parentHandle: Long,
        order: SortOrder,
    ): List<TypedVideoNode> = withContext(ioDispatcher) {
        getMegaNodeByCategoryFromFolderLink(
            parentId = NodeId(parentHandle),
            searchCategory = SearchCategory.VIDEO,
            order = order,
            recursive = false
        ).mapNotNull { megaNode ->
            convertToTypedVideoNode(megaNode)
        }
    }

    override suspend fun getAudioNodesFromPublicLinks(order: SortOrder): List<TypedAudioNode> =
        withContext(ioDispatcher) {
            getMegaNodeByCategory(
                searchCategory = SearchCategory.AUDIO,
                order = order,
                searchTarget = SearchTarget.LINKS_SHARE
            ).mapNotNull { node ->
                convertToTypedAudioNode(node)
            }
        }

    override suspend fun getVideoNodesFromPublicLinks(order: SortOrder): List<TypedVideoNode> =
        withContext(ioDispatcher) {
            getMegaNodeByCategory(
                searchCategory = SearchCategory.VIDEO,
                order = order,
                searchTarget = SearchTarget.LINKS_SHARE
            ).mapNotNull { node ->
                convertToTypedVideoNode(node)
            }
        }


    override suspend fun getAudioNodesFromInShares(order: SortOrder): List<TypedAudioNode> =
        withContext(ioDispatcher) {
            getMegaNodeByCategory(
                searchCategory = SearchCategory.AUDIO,
                order = order,
                searchTarget = SearchTarget.INCOMING_SHARE
            ).mapNotNull { node ->
                convertToTypedAudioNode(node)
            }
        }

    override suspend fun getVideoNodesFromInShares(order: SortOrder): List<TypedVideoNode> =
        withContext(ioDispatcher) {
            getMegaNodeByCategory(
                searchCategory = SearchCategory.VIDEO,
                order = order,
                searchTarget = SearchTarget.INCOMING_SHARE
            ).mapNotNull { node ->
                convertToTypedVideoNode(node)
            }
        }

    override suspend fun getAudioNodesFromOutShares(
        lastHandle: Long,
        order: SortOrder,
    ): List<TypedAudioNode> = withContext(ioDispatcher) {
        getMegaNodeByCategory(
            searchCategory = SearchCategory.AUDIO,
            order = order,
            parentId = NodeId(lastHandle),
            searchTarget = SearchTarget.OUTGOING_SHARE
        ).mapNotNull { node ->
            convertToTypedAudioNode(node)
        }
    }

    override suspend fun getVideoNodesFromOutShares(
        lastHandle: Long,
        order: SortOrder,
    ): List<TypedVideoNode> = withContext(ioDispatcher) {
        getMegaNodeByCategory(
            searchCategory = SearchCategory.VIDEO,
            order = order,
            parentId = NodeId(lastHandle),
            searchTarget = SearchTarget.OUTGOING_SHARE
        ).mapNotNull { megaNode ->
            convertToTypedVideoNode(megaNode)
        }
    }

    override suspend fun getAudioNodesByEmail(email: String): List<TypedAudioNode>? =
        withContext(ioDispatcher) {
            megaApi.getContact(email)?.let { megaUser ->
                megaApi.getInShares(megaUser).filter { megaNode ->
                    megaNode.isFile && filterByNodeName(true, megaNode.name)
                }.mapNotNull { node ->
                    convertToTypedAudioNode(node)
                }
            }
        }

    override suspend fun getVideoNodesByEmail(email: String): List<TypedVideoNode>? =
        withContext(ioDispatcher) {
            megaApi.getContact(email)?.let { megaUser ->
                megaApi.getInShares(megaUser).filter { megaNode ->
                    megaNode.isFile && filterByNodeName(false, megaNode.name)
                }.mapNotNull { node ->
                    convertToTypedVideoNode(node)
                }
            }
        }

    override suspend fun getAudioNodesByHandles(handles: List<Long>): List<TypedAudioNode> {
        val offlineMap = getAllOfflineNodeHandle()
        return handles.mapNotNull { handle ->
            megaApi.getMegaNodeByHandle(handle)
        }.mapNotNull { node ->
            convertToTypedAudioNode(node = node, offline = offlineMap[node.handle.toString()])
        }
    }

    override suspend fun getVideoNodesByHandles(handles: List<Long>): List<TypedVideoNode> {
        val offlineMap = getAllOfflineNodeHandle()
        return handles.mapNotNull { handle ->
            megaApi.getMegaNodeByHandle(handle)
        }.mapNotNull { node ->
            convertToTypedVideoNode(node = node, offline = offlineMap[node.handle.toString()])
        }
    }

    private suspend fun getAllOfflineNodeHandle() =
        megaLocalRoomGateway.getAllOfflineInfo().associateBy { it.handle }

    override suspend fun getVideoNodeByHandle(handle: Long, attemptFromFolderApi: Boolean) =
        withContext(ioDispatcher) {
            getMegaNodeByHandle(NodeId(handle), attemptFromFolderApi)
                ?.let { megaNode ->
                    convertToTypedVideoNode(
                        node = megaNode,
                        offline = getOfflineNode(megaNode.handle)
                    )
                }
        }

    override suspend fun getAudioNodeByHandle(handle: Long, attemptFromFolderApi: Boolean) =
        withContext(ioDispatcher) {
            getMegaNodeByHandle(NodeId(handle), attemptFromFolderApi)
                ?.let { megaNode ->
                    convertToTypedAudioNode(
                        node = megaNode,
                        offline = getOfflineNode(megaNode.handle)
                    )
                }
        }

    override suspend fun deleteMediaPlaybackInfo(mediaHandle: Long) {
        megaLocalRoomGateway.deletePlaybackInfo(mediaHandle)
        // The cache belongs to the legacy audio player, so only the deleted item's own entry is
        // dropped — video deletes go through the same method and must not discard an unrelated
        // audio position that has not been flushed yet.
        if (latestAudioPlaybackInfo?.mediaHandle == mediaHandle) {
            latestAudioPlaybackInfo = null
        }
    }

    override suspend fun clearAllPlaybackInfos() {
        megaLocalRoomGateway.clearAllPlaybackInfos()
        // The legacy audio player keeps the latest position in memory until its own teardown
        // saves it. Dropping the cache here stops that save from writing the cleared record
        // back after a logout.
        latestAudioPlaybackInfo = null
    }

    override suspend fun saveAudioPlaybackInfo() {
        latestAudioPlaybackInfo?.let {
            megaLocalRoomGateway.insertOrUpdatePlaybackInfo(it)
        }
    }

    override suspend fun updateAudioPlaybackInfo(info: MediaPlaybackInfo) {
        if (info.mediaHandle != MediaPlaybackInfo.INVALID_MEDIA_HANDLE) {
            latestAudioPlaybackInfo = info
        }
    }

    override suspend fun updateAndPersistPlaybackInfo(info: MediaPlaybackInfo) {
        if (info.mediaHandle == MediaPlaybackInfo.INVALID_MEDIA_HANDLE) return
        withContext(ioDispatcher) {
            megaLocalRoomGateway.insertOrUpdatePlaybackInfo(info)
        }
    }

    override suspend fun getMediaPlaybackInfo(handle: Long): MediaPlaybackInfo? =
        withContext(ioDispatcher) {
            megaLocalRoomGateway.getMediaPlaybackInfo(handle)
        }

    override suspend fun getMediaPlaybackSpeed(handle: Long): MediaPlaybackSpeed? =
        withContext(ioDispatcher) {
            megaLocalRoomGateway.getMediaPlaybackSpeed(handle)
        }

    override suspend fun insertOrUpdateMediaPlaybackSpeed(speed: MediaPlaybackSpeed) {
        withContext(ioDispatcher) {
            megaLocalRoomGateway.insertOrUpdateMediaPlaybackSpeed(speed)
        }
    }

    override suspend fun deleteMediaPlaybackSpeed(handle: Long) {
        withContext(ioDispatcher) {
            megaLocalRoomGateway.deleteMediaPlaybackSpeed(handle)
        }
    }

    override suspend fun clearAllMediaPlaybackSpeeds() {
        withContext(ioDispatcher) {
            megaLocalRoomGateway.clearAllMediaPlaybackSpeeds()
        }
    }

    override suspend fun insertMigratedVideoPlaybackInfos(infos: List<MediaPlaybackInfo>) =
        withContext(ioDispatcher) {
            megaLocalRoomGateway.insertMigratedPlaybackInfos(infos)
        }

    override suspend fun getLegacyVideoPlaybackInfos(): List<MediaPlaybackInfo>? =
        withContext(ioDispatcher) {
            // A failure to read the record is left to propagate. Swallowing it would look like an
            // absent record to the caller, which marks the migration done and drops every legacy
            // position for good; letting it through costs one retry on the next start instead.
            val json = appPreferencesGateway
                .monitorString(PREFERENCE_KEY_VIDEO_EXIT_TIME, null)
                .firstOrNull()
                ?: return@withContext null

            // Content that cannot be parsed is a different case: retrying will not fix it, so the
            // record is dropped and the migration is allowed to complete.
            runCatching {
                Gson().fromJson<Map<Long, PlaybackInformation>>(
                    json,
                    object : TypeToken<Map<Long, PlaybackInformation>>() {}.type
                )
            }.onFailure {
                Timber.e(it, "Legacy video playback record unreadable, dropping it")
            }.getOrNull()
                ?.map { (handle, info) ->
                    MediaPlaybackInfo(
                        mediaHandle = handle,
                        totalDuration = info.totalDuration,
                        currentPosition = info.currentPosition,
                        mediaType = MediaType.Video,
                    )
                }
        }

    override suspend fun isVideoPlaybackInfoMigrated(): Boolean = withContext(ioDispatcher) {
        appPreferencesGateway
            .monitorBoolean(PREFERENCE_KEY_VIDEO_PLAYBACK_MIGRATED, false)
            .firstOrNull() ?: false
    }

    override suspend fun setVideoPlaybackInfoMigrated() = withContext(ioDispatcher) {
        appPreferencesGateway.putBoolean(PREFERENCE_KEY_VIDEO_PLAYBACK_MIGRATED, true)
    }

    private suspend fun getMegaNodeByHandle(nodeId: NodeId, attemptFromFolderApi: Boolean = false) =
        megaApi.getMegaNodeByHandle(nodeId.longValue)
            ?: takeIf { attemptFromFolderApi }
                ?.let { megaApiFolder.getMegaNodeByHandle(nodeId.longValue) }
                ?.let { megaApiFolder.authorizeNode(it) }

    private suspend fun getOfflineNode(handle: Long) =
        megaLocalRoomGateway.getOfflineInformation(handle)

    override suspend fun getUserNameByEmail(email: String): String? =
        withContext(ioDispatcher) {
            megaApi.getContact(email)?.let { megaUser ->
                getMegaUserNameDB(megaUser)
            }
        }

    override suspend fun megaApiHttpServerStop() = withContext(ioDispatcher) {
        megaApi.httpServerStop()
    }

    override suspend fun megaApiFolderHttpServerStop() = withContext(ioDispatcher) {
        megaApiFolder.httpServerStop()
    }

    override suspend fun megaApiHttpServerIsRunning(): Int = withContext(ioDispatcher) {
        megaApi.httpServerIsRunning()
    }

    override suspend fun megaApiFolderHttpServerIsRunning(): Int = withContext(ioDispatcher) {
        megaApiFolder.httpServerIsRunning()
    }

    override suspend fun megaApiHttpServerStart() = withContext(ioDispatcher) {
        megaApi.httpServerStart()
    }

    override suspend fun megaApiFolderHttpServerStart() = withContext(ioDispatcher) {
        megaApiFolder.httpServerStart()
    }

    override suspend fun megaApiHttpServerSetMaxBufferSize(bufferSize: Int) =
        withContext(ioDispatcher) {
            megaApi.httpServerSetMaxBufferSize(bufferSize)
        }

    override suspend fun megaApiFolderHttpServerSetMaxBufferSize(bufferSize: Int) =
        withContext(ioDispatcher) {
            megaApiFolder.httpServerSetMaxBufferSize(bufferSize)
        }

    override suspend fun getLocalFilePath(typedFileNode: TypedFileNode?): String? =
        withContext(ioDispatcher) {
            typedFileNode?.let {
                localNodeFileFinder(
                    name = it.name,
                    size = it.size,
                    modificationTime = it.modificationTime,
                    fingerprint = it.fingerprint,
                )?.path
            }
        }

    override suspend fun deletePlaybackInformation(mediaId: Long) {
        playbackInfoMap.remove(mediaId)
    }

    override suspend fun clearPlaybackInformation() = withContext(ioDispatcher) {
        playbackInfoMap.clear()
        appPreferencesGateway.putString(
            PREFERENCE_KEY_VIDEO_EXIT_TIME,
            Json.encodeToString(playbackInfoMap)
        )
    }

    override suspend fun savePlaybackTimes() {
        appPreferencesGateway.putString(
            PREFERENCE_KEY_VIDEO_EXIT_TIME,
            Gson().toJson(playbackInfoMap)
        )
    }

    override suspend fun updatePlaybackInformation(playbackInformation: PlaybackInformation) {
        playbackInformation.mediaId?.let { mediaId ->
            playbackInfoMap[mediaId] = playbackInformation
        }
    }

    override fun monitorPlaybackTimes(): Flow<Map<Long, PlaybackInformation>?> =
        appPreferencesGateway.monitorString(
            PREFERENCE_KEY_VIDEO_EXIT_TIME,
            null
        ).map { jsonString ->
            jsonString?.let {
                runCatching {
                    Gson().fromJson<Map<Long, PlaybackInformation>?>(
                        it,
                        object : TypeToken<Map<Long, PlaybackInformation>>() {}.type
                    )
                        .let { infoMap ->
                            // If the playbackInfoMap is empty, using the local information
                            // else using the current playbackInfoMap
                            if (playbackInfoMap.isEmpty() && infoMap != null) {
                                playbackInfoMap.putAll(infoMap)
                            }
                        }
                }.onFailure { error ->
                    // Log the error jsonString and clear it.
                    Timber.e(error, "The error jsonString: $jsonString")
                    playbackInfoMap.clear()
                    appPreferencesGateway.putString(
                        PREFERENCE_KEY_VIDEO_EXIT_TIME,
                        Gson().toJson(playbackInfoMap)
                    )
                }
                playbackInfoMap
            }
        }

    override suspend fun getSubtitleFileInfoList(fileSuffix: String) =
        withContext(ioDispatcher) {
            getMegaNodeByCategory(
                query = fileSuffix,
                searchCategory = SearchCategory.ALL,
                order = SortOrder.ORDER_DEFAULT_DESC
            ).map { megaNode ->
                subtitleFileInfoMapper(
                    id = megaNode.handle,
                    name = megaNode.name,
                    parentName = megaApi.getParentNode(megaNode)?.name,
                    isMarkedSensitive = megaNode.isMarkedSensitive,
                    isSensitiveInherited = megaApi.isSensitiveInherited(megaNode)
                )
            }
        }

    override suspend fun getSubtitleFileLocalLink(handle: Long) =
        withContext(ioDispatcher) {
            megaApi.getMegaNodeByHandle(handle)?.let { megaApi.httpServerGetLocalLink(it) }
        }

    override fun monitorAudioBackgroundPlayEnabled() =
        mediaPlayerPreferencesGateway.monitorAudioBackgroundPlayEnabled()

    override suspend fun setAudioBackgroundPlayEnabled(value: Boolean) =
        mediaPlayerPreferencesGateway.setAudioBackgroundPlayEnabled(value)

    override fun monitorAudioShuffleEnabled() =
        mediaPlayerPreferencesGateway.monitorAudioShuffleEnabled()

    override suspend fun setAudioShuffleEnabled(value: Boolean) =
        mediaPlayerPreferencesGateway.setAudioShuffleEnabled(value)

    override fun monitorAudioContinuousPlaybackEnabled() =
        mediaPlayerPreferencesGateway.monitorAudioContinuousPlaybackEnabled()

    override suspend fun setAudioContinuousPlaybackEnabled(value: Boolean) =
        mediaPlayerPreferencesGateway.setAudioContinuousPlaybackEnabled(value)

    override fun monitorAudioContinuousPlaybackAutoEnabled() =
        mediaPlayerPreferencesGateway.monitorAudioContinuousPlaybackAutoEnabled()

    override suspend fun setAudioContinuousPlaybackAutoEnabled(value: Boolean) =
        mediaPlayerPreferencesGateway.setAudioContinuousPlaybackAutoEnabled(value)

    override fun monitorAudioRepeatMode() =
        mediaPlayerPreferencesGateway.monitorAudioRepeatMode().map {
            repeatToggleModeMapper(it)
        }

    override suspend fun setAudioRepeatMode(value: Int) =
        mediaPlayerPreferencesGateway.setAudioRepeatMode(value)

    override fun monitorVideoRepeatMode() =
        mediaPlayerPreferencesGateway.monitorVideoRepeatMode().map {
            repeatToggleModeMapper(it)
        }

    override suspend fun setVideoRepeatMode(value: Int) =
        mediaPlayerPreferencesGateway.setVideoRepeatMode(value)

    override fun monitorVideoShuffleEnabled() =
        mediaPlayerPreferencesGateway.monitorVideoShuffleEnabled()

    override suspend fun setVideoShuffleEnabled(value: Boolean) =
        mediaPlayerPreferencesGateway.setVideoShuffleEnabled(value)

    private fun filterByNodeName(isAudio: Boolean, name: String): Boolean =
        MimeTypeList.typeForName(name).let { mimeType ->
            if (isAudio) {
                mimeType.isAudio && !mimeType.isAudioNotSupported
            } else {
                mimeType.isVideo && !mimeType.isVideoNotSupported
            }
        }

    private suspend fun getMegaUserNameDB(user: MegaUser): String? =
        megaLocalRoomGateway.getContactByHandle(user.handle)?.let { megaContactDB ->
            when {
                megaContactDB.nickname.isNullOrEmpty().not() -> {
                    megaContactDB.nickname
                }

                megaContactDB.firstName.isNullOrEmpty().not() -> {
                    if (megaContactDB.lastName.isNullOrEmpty().not()) {
                        "${megaContactDB.firstName} ${megaContactDB.lastName}"
                    } else {
                        megaContactDB.firstName
                    }
                }

                megaContactDB.lastName.isNullOrEmpty().not() -> {
                    megaContactDB.lastName
                }

                else -> {
                    megaContactDB.email
                }
            } ?: user.email
        }

    override suspend fun getVideosBySearchType(
        handle: Long,
        searchString: String,
        recursive: Boolean,
        order: SortOrder,
    ): List<TypedVideoNode> {
        val nodes = getMegaNodeByCategory(
            parentId = NodeId(handle),
            recursive = recursive,
            query = searchString,
            searchCategory = SearchCategory.VIDEO,
            order = order
        )
        return nodes.mapNotNull { node ->
            convertToTypedVideoNode(node)
        }
    }

    private suspend fun getMegaNodeByCategory(
        parentId: NodeId? = null,
        recursive: Boolean = true,
        query: String = "",
        searchCategory: SearchCategory,
        order: SortOrder,
        searchTarget: SearchTarget = SearchTarget.ROOT_NODES,
    ): List<MegaNode> {
        val token = cancelTokenProvider.getOrCreateCancelToken()
        val filter = searchFilterMapper(
            parentHandle = parentId,
            searchQuery = query,
            searchTarget = searchTarget,
            searchCategory = searchCategory,
        )
        return if (recursive) {
            megaApi.searchWithFilter(
                filter = filter,
                order = sortOrderIntMapper(order),
                megaCancelToken = token
            )
        } else {
            megaApi.getChildren(
                filter = filter,
                order = sortOrderIntMapper(order),
                megaCancelToken = token
            )
        }
    }

    private suspend fun getMegaNodeByCategoryFromFolderLink(
        parentId: NodeId = NodeId(-1L),
        recursive: Boolean = true,
        query: String = "",
        searchCategory: SearchCategory,
        order: SortOrder,
    ): List<MegaNode> {
        val token = cancelTokenProvider.getOrCreateCancelToken()
        val filter = searchFilterMapper(
            parentHandle = parentId,
            searchQuery = query,
            searchTarget = SearchTarget.ROOT_NODES,
            searchCategory = searchCategory,
        )
        return if (recursive) {
            megaApiFolder.search(
                filter = filter,
                order = sortOrderIntMapper(order),
                megaCancelToken = token
            )
        } else {
            megaApiFolder.getChildren(
                filter = filter,
                order = sortOrderIntMapper(order),
                megaCancelToken = token
            )
        }
    }

    private suspend fun convertToTypedVideoNode(
        node: MegaNode,
        offline: Offline? = null,
    ): TypedVideoNode? = node.convertToFileNode(offline)?.let { fileNode ->
        typedVideoNodeMapper(
            fileNode = fileNode,
            node.duration
        )
    }

    private suspend fun convertToTypedAudioNode(
        node: MegaNode,
        offline: Offline? = null,
    ): TypedAudioNode? = node.convertToFileNode(offline)?.let { fileNode ->
        typedAudioNodeMapper(
            fileNode = fileNode,
            node.duration,
        )
    }

    private suspend fun MegaNode.convertToFileNode(offline: Offline?) = fileNodeMapper(
        megaNode = this, requireSerializedData = true, offline = offline
    )

    companion object {
        private const val PREFERENCE_KEY_VIDEO_EXIT_TIME = "PREFERENCE_KEY_VIDEO_EXIT_TIME"
        private const val PREFERENCE_KEY_VIDEO_PLAYBACK_MIGRATED =
            "PREFERENCE_KEY_VIDEO_PLAYBACK_MIGRATED"
    }
}
