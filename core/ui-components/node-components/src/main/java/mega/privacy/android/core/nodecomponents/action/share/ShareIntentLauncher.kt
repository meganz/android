package mega.privacy.android.core.nodecomponents.action.share

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.ensureActive
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.mapper.NodeShareContentUrisIntentMapper
import mega.privacy.android.domain.entity.node.NodeShareContentUri
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.shared.resources.R as sharedResR
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * Starts the system share chooser for local files and links, for the [NodeShareStrategy]
 * implementations.
 */
internal class ShareIntentLauncher @Inject constructor(
    private val nodeShareContentUrisIntentMapper: NodeShareContentUrisIntentMapper,
) {

    /**
     * Shares the local [file] of [node].
     */
    fun shareFile(node: TypedFileNode, file: File, provider: SingleNodeActionProvider) {
        val shareIntent = nodeShareContentUrisIntentMapper(
            title = node.name,
            content = NodeShareContentUri.LocalContentUris(listOf(file)),
            mimeType = node.type.mimeType
        )
        provider.coroutineScope.ensureActive()
        startChooser(provider.context, shareIntent)
    }

    /**
     * Shares the local [files] of [nodes]. The intent type is the MIME type of [fileNodes] when
     * they all have the same type, and any type otherwise.
     */
    fun shareFiles(
        context: Context,
        nodes: List<TypedNode>,
        fileNodes: List<TypedFileNode>,
        files: List<File>,
    ) {
        val similarTypes = fileNodes.groupBy { it.type.mimeType }
        val intentType = if (similarTypes.size == 1) {
            similarTypes.keys.first()
        } else {
            "*/*"
        }
        val shareIntent = nodeShareContentUrisIntentMapper(
            title = getTitle(nodes),
            content = NodeShareContentUri.LocalContentUris(files),
            mimeType = intentType
        )
        startChooser(context, shareIntent)
    }

    /**
     * Shares [links] of [selectedNodes]. Nothing happens when [links] is empty.
     */
    fun shareLinks(context: Context, links: List<String>, selectedNodes: List<TypedNode>) {
        if (links.isNotEmpty()) {
            val title = getTitle(selectedNodes)
            val shareIntent = nodeShareContentUrisIntentMapper(
                title = title,
                content = NodeShareContentUri.RemoteContentUris(links)
            )
            startChooser(context, shareIntent)
        }
    }

    /**
     * Shares the link [path] of the node with [name].
     */
    fun startShareIntent(context: Context, path: String, name: String) {
        val shareIntent = nodeShareContentUrisIntentMapper(
            title = name,
            content = NodeShareContentUri.RemoteContentUris(listOf(path))
        )
        startChooser(context, shareIntent)
    }

    private fun startChooser(context: Context, shareIntent: Intent) {
        context.startActivity(
            Intent.createChooser(
                shareIntent,
                context.getString(sharedResR.string.general_share)
            )
        )
    }

    private fun getTitle(selectedNodes: List<TypedNode>): String {
        return if (selectedNodes.size == 1) {
            selectedNodes.first().name
        } else {
            "${UUID.randomUUID()}"
        }
    }
}
