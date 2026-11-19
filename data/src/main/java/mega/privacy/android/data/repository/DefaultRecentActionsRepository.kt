package mega.privacy.android.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import mega.privacy.android.data.extensions.getRequestListener
import mega.privacy.android.data.gateway.MegaLocalRoomGateway
import mega.privacy.android.data.gateway.api.MegaApiGateway
import mega.privacy.android.data.mapper.recentactions.NodeInfoForRecentActionsMapper
import mega.privacy.android.data.mapper.recentactions.RecentActionBucketMapper
import mega.privacy.android.data.mapper.recentactions.RecentActionsMapper
import mega.privacy.android.domain.entity.RecentActionBucketUnTyped
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.extension.mapAsync
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.RecentActionsRepository
import nz.mega.sdk.MegaRecentActionBucket
import timber.log.Timber
import javax.inject.Inject

/**
 * Default implementation of [RecentActionsRepository]
 */
internal class DefaultRecentActionsRepository @Inject constructor(
    private val megaApiGateway: MegaApiGateway,
    private val recentActionsMapper: RecentActionsMapper,
    private val recentActionBucketMapper: RecentActionBucketMapper,
    private val nodeInfoForRecentActionsMapper: NodeInfoForRecentActionsMapper,
    private val megaLocalRoomGateway: MegaLocalRoomGateway,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RecentActionsRepository {
    private val recentActivityCleared = MutableSharedFlow<Unit>()

    override suspend fun getRecentActions(
        excludeSensitives: Boolean,
        maxBucketCount: Int,
    ) = withContext(ioDispatcher) {
        runCatching {
            val offlineItems = getOfflineItems()
            val list = getMegaRecentAction(excludeSensitives = excludeSensitives)
                .take(maxBucketCount)
                .map { bucket ->
                    bucket to megaApiGateway.getNodesFromMegaNodeList(bucket.nodes)
                }.mapAsync {
                    recentActionBucketMapper(
                        megaRecentActionBucket = it.first,
                        megaNodes = it.second,
                        offlineItems = offlineItems,
                    )
                }
            return@withContext list
        }.onFailure {
            Timber.e(it)
        }
        return@withContext emptyList()
    }

    override suspend fun clearRecentActions(until: Long): Long = withContext(ioDispatcher) {
        suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("clearRecentActions") {
                it.number
            }
            megaApiGateway.clearRecentActions(until, listener)
        }.also {
            recentActivityCleared.emit(Unit)
        }
    }

    override fun monitorRecentActivityCleared(): Flow<Unit> = recentActivityCleared.asSharedFlow()

    override suspend fun getNodeInfo(nodeId: NodeId) = withContext(ioDispatcher) {
        megaApiGateway.getMegaNodeByHandle(nodeId.longValue)?.let {
            nodeInfoForRecentActionsMapper(
                megaNode = it,
                isPendingShare = megaApiGateway.isPendingShare(it)
            )
        }
    }

    override suspend fun getRecentActionBucketById(
        id: String,
        excludeSensitives: Boolean,
    ): RecentActionBucketUnTyped? = withContext(ioDispatcher) {
        val result = suspendCancellableCoroutine { continuation ->
            val listener = continuation.getRequestListener("getRecentActionById") {
                megaApiGateway.copyBucketList(it.recentActions)
            }
            megaApiGateway.getRecentBucketById(id, excludeSensitives, listener)
        }

        if (result.size() > 0) {
            val bucket = megaApiGateway.copyBucket(result.get(0))
            recentActionBucketMapper(
                megaRecentActionBucket = bucket,
                megaNodes = megaApiGateway.getNodesFromMegaNodeList(bucket.nodes),
                offlineItems = getOfflineItems(),
            )
        } else {
            return@withContext null
        }
    }

    private suspend fun getOfflineItems() =
        megaLocalRoomGateway.getAllOfflineInfo().associateBy { it.handle }

    private suspend fun getMegaRecentAction(
        excludeSensitives: Boolean,
    ): List<MegaRecentActionBucket> =
        withContext(ioDispatcher) {
            val result = suspendCancellableCoroutine { continuation ->
                val listener = continuation.getRequestListener("getRecentActionsAsync") {
                    megaApiGateway.copyBucketList(it.recentActions)
                }
                megaApiGateway.getRecentActionsAsync(DAYS, MAX_NODES, excludeSensitives, listener)
            }
            recentActionsMapper(result).map {
                megaApiGateway.copyBucket(it)
            }
        }

    companion object {
        /**
         * Default and recommended value for getting recent actions in the last days.
         */
        private const val DAYS = 30L

        /**
         * Default and recommended value for getting recent actions for a maximum value of nodes.
         */
        private const val MAX_NODES = 500L
    }
}
