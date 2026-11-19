package mega.privacy.android.app.presentation.versions.opener

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import mega.privacy.android.app.presentation.imagepreview.ImagePreviewActivity
import mega.privacy.android.app.presentation.imagepreview.fetcher.DefaultImageNodeFetcher
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewFetcherSource
import mega.privacy.android.app.presentation.imagepreview.model.ImagePreviewMenuSource
import mega.privacy.android.app.presentation.versions.model.VersionFileOpenAction
import mega.privacy.android.app.utils.Constants.VERSIONS_ADAPTER
import mega.privacy.android.app.utils.wrapper.MegaNodeUtilWrapper
import mega.privacy.android.data.qualifier.MegaApi
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.navigation.MegaNavigator
import nz.mega.sdk.MegaApiAndroid
import nz.mega.sdk.MegaNode
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Default implementation of [VersionFileOpener]. It opens the viewers in the same way as the
 * legacy [mega.privacy.android.app.main.VersionsFileActivity].
 */
class VersionFileOpenerImpl @Inject constructor(
    private val megaNavigator: MegaNavigator,
    private val megaNodeUtilWrapper: MegaNodeUtilWrapper,
    @MegaApi private val megaApi: MegaApiAndroid,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : VersionFileOpener {

    override suspend fun open(context: Context, action: VersionFileOpenAction): Boolean =
        try {
            when (action) {
                is VersionFileOpenAction.Image -> openImage(context, action)
                is VersionFileOpenAction.Media -> openMedia(context, action)
                is VersionFileOpenAction.Url -> getMegaNode(action)?.let { node ->
                    megaNodeUtilWrapper.manageURLNode(context, megaApi, node)
                    true
                } ?: false

                is VersionFileOpenAction.Pdf -> openPdf(context, action)
                is VersionFileOpenAction.Text -> getMegaNode(action)?.let { node ->
                    megaNodeUtilWrapper.manageTextFileIntent(context, node, VERSIONS_ADAPTER)
                    true
                } ?: false
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to open the version")
            false
        }

    private fun openImage(context: Context, action: VersionFileOpenAction.Image): Boolean {
        val handle = action.nodeId.longValue
        context.startActivity(
            ImagePreviewActivity.createIntent(
                context = context,
                imageSource = ImagePreviewFetcherSource.DEFAULT,
                menuOptionsSource = ImagePreviewMenuSource.FILE,
                anchorImageNodeId = action.nodeId,
                params = mapOf(DefaultImageNodeFetcher.NODE_IDS to longArrayOf(handle)),
            )
        )
        return true
    }

    private suspend fun openMedia(context: Context, action: VersionFileOpenAction.Media): Boolean {
        when (val content = action.content) {
            is NodeContentUri.LocalContentUri -> megaNavigator.openMediaPlayerActivityByLocalFile(
                context = context,
                localFile = content.file,
                handle = action.nodeId.longValue,
                parentId = action.parentId.longValue,
                viewType = VERSIONS_ADAPTER,
            )

            is NodeContentUri.RemoteContentUri -> megaNavigator.openMediaPlayerActivity(
                context = context,
                contentUri = content,
                name = action.name,
                handle = action.nodeId.longValue,
                parentId = action.parentId.longValue,
                viewType = VERSIONS_ADAPTER,
            )
        }
        return true
    }

    private fun openPdf(context: Context, action: VersionFileOpenAction.Pdf): Boolean {
        megaNavigator.openPdfViewer(
            context = context,
            nodeHandle = action.nodeId.longValue,
            fileName = action.name,
            mimeType = action.mimeType,
            content = action.content,
            nodeSourceType = NodeSourceType.VERSIONS,
        )
        return true
    }

    private suspend fun getMegaNode(action: VersionFileOpenAction): MegaNode? =
        withContext(ioDispatcher) { megaApi.getNodeByHandle(action.nodeId.longValue) }
            .also { if (it == null) Timber.e("The version is not found") }
}
