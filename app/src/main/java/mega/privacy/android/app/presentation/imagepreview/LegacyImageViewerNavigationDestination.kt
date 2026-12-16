package mega.privacy.android.app.presentation.imagepreview

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import mega.privacy.android.app.presentation.imagepreview.fetcher.DefaultImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.FolderLinkImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.FolderLinkMediaDiscoveryImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.PublicFileImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.fetcher.RecentsBucketImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.navigation.contract.transparent.transparentMetadata
import mega.privacy.android.navigation.destination.LegacyImageViewerNavKey
import mega.privacy.android.shared.nodes.model.NodeSourceTypeInt

fun EntryProviderScope<NavKey>.legacyImageViewerScreen(
    removeDestination: () -> Unit,
) {
    entry<LegacyImageViewerNavKey>(
        metadata = transparentMetadata()
    ) { key ->
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            val intent = when (key.nodeSourceType) {
                NodeSourceTypeInt.RECENTS_BUCKET_ADAPTER -> {
                    val bucketId = key.bucketId
                    ImagePreviewActivity.createIntent(
                        context = context,
                        imageSource = if (bucketId != null) {
                            ImagePreviewFetcherSource.RECENTS_BUCKET
                        } else {
                            ImagePreviewFetcherSource.DEFAULT
                        },
                        menuOptionsSource = if (key.isInShare) ImagePreviewMenuSource.SHARED_ITEMS else ImagePreviewMenuSource.DEFAULT,
                        anchorImageNodeId = NodeId(key.nodeHandle),
                        params = if (bucketId != null) {
                            mapOf(
                                RecentsBucketImageNodeFetcher.BUCKET_ID to bucketId,
                                RecentsBucketImageNodeFetcher.ANCHOR_NODE_ID to key.nodeHandle,
                            )
                        } else {
                            key.nodeIds?.let { nodeIds ->
                                mapOf(DefaultImageNodeFetcher.NODE_IDS to nodeIds.toLongArray())
                            } ?: emptyMap()
                        },
                        enableAddToAlbum = true,
                    )
                }

                NodeSourceTypeInt.FOLDER_LINK_ADAPTER -> {
                    val (imageSource, params) = folderLinkImagePreviewFetcher(key)
                    ImagePreviewActivity.createIntent(
                        context = context,
                        imageSource = imageSource,
                        menuOptionsSource = ImagePreviewMenuSource.FOLDER_LINK,
                        anchorImageNodeId = NodeId(key.nodeHandle),
                        isForeign = true,
                        params = params,
                        publicLinkUrl = key.url,
                    )
                }

                NodeSourceTypeInt.FILE_LINK_ADAPTER -> ImagePreviewActivity.createIntent(
                    context = context,
                    imageSource = ImagePreviewFetcherSource.PUBLIC_FILE,
                    menuOptionsSource = ImagePreviewMenuSource.PUBLIC_FILE,
                    anchorImageNodeId = NodeId(key.nodeHandle),
                    params = mapOf(PublicFileImageNodeFetcher.URL to (key.url ?: "")),
                )

                else -> {
                    val nodeIds = key.nodeIds
                    key.nodeSourceType?.let { nodeSourceType ->
                        ImagePreviewActivity.createIntent(
                            context = context,
                            fileNodeId = key.nodeHandle,
                            parentNodeId = key.parentNodeHandle,
                            nodeSourceType = nodeSourceType,
                            orderedNodeIds = nodeIds,
                        )
                    } ?: nodeIds?.let {
                        ImagePreviewActivity.createIntent(
                            context = context,
                            imageSource = ImagePreviewFetcherSource.DEFAULT,
                            menuOptionsSource = ImagePreviewMenuSource.DEFAULT,
                            anchorImageNodeId = NodeId(key.nodeHandle),
                            params = mapOf(
                                DefaultImageNodeFetcher.NODE_IDS to nodeIds.toLongArray(),
                                DefaultImageNodeFetcher.PRESERVE_ORDER to key.preserveNodeIdsOrder,
                            ),
                        )
                    }
                }
            }
            intent?.let {
                context.startActivity(it)
            }

            // Immediately pop this destination from the back stack
            removeDestination()
        }
    }
}

/**
 * Selects the fetcher source and params for an image opened from a folder link.
 *
 * Media discovery sends [LegacyImageViewerNavKey.nodeIds] so that the viewer pages through the
 * displayed media, which can come from sub-folders. Without node IDs, the viewer pages through
 * the children of [LegacyImageViewerNavKey.parentNodeHandle] only.
 */
internal fun folderLinkImagePreviewFetcher(
    key: LegacyImageViewerNavKey,
): Pair<ImagePreviewFetcherSource, Map<String, Any>> {
    val nodeIds = key.nodeIds ?: return ImagePreviewFetcherSource.FOLDER_LINK to mapOf(
        FolderLinkImageNodeFetcher.PARENT_ID to key.parentNodeHandle,
    )
    return ImagePreviewFetcherSource.FOLDER_LINK_MEDIA_DISCOVERY to mapOf(
        FolderLinkMediaDiscoveryImageNodeFetcher.PARENT_ID to key.parentNodeHandle,
        FolderLinkMediaDiscoveryImageNodeFetcher.NODE_IDS to nodeIds.toLongArray(),
        FolderLinkMediaDiscoveryImageNodeFetcher.PRESERVE_ORDER to key.preserveNodeIdsOrder,
    )
}

