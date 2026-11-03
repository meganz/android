package mega.privacy.android.feature.zipbrowser.options

import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNode
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeRequest
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.usecase.zipbrowser.GetZipArchiveIndexUseCase
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import mega.privacy.android.shared.nodes.mapper.ZipEntryNodeMapper
import timber.log.Timber
import javax.inject.Inject

/**
 * Loads the node of an entry that the zip browser shows.
 *
 * The node is built from the index of the zip file, so nothing is decompressed. The actions
 * extract the entry when they need its content. The cloud is not asked, because the node id of an
 * entry is its index in the zip file and can be equal to the handle of an unrelated cloud node.
 */
class ZipEntryNodeOptionsNodeLoader @Inject constructor(
    private val getZipArchiveIndexUseCase: GetZipArchiveIndexUseCase,
    private val zipEntryNodeMapper: ZipEntryNodeMapper,
) : NodeOptionsNodeLoader {

    override val supportedSourceTypes = setOf(NodeSourceType.ZIP_BROWSER)

    override suspend fun load(request: NodeOptionsNodeRequest): NodeOptionsNode? {
        val zipFilePath = request.zipFilePath ?: return null
        val zipEntryPath = request.zipEntryPath ?: return null
        return runCatching {
            val index = getZipArchiveIndexUseCase(zipFilePath)
            index.entries[zipEntryPath]?.let { entry -> zipEntryNodeMapper(entry, index) }
        }.onFailure {
            Timber.e(it, "Failed to read the zip entry that the options sheet was opened on")
        }.getOrNull()?.let { NodeOptionsNode(node = it, isOwnedByAnotherUser = false) }
    }
}
