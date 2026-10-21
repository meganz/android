package mega.privacy.android.core.nodecomponents.action.info

import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.qualifier.CloudNodeInfoSources
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.navigation.MegaNavigator
import mega.privacy.android.navigation.destination.FileInfoNavKey
import javax.inject.Inject

/**
 * Opens the file info screen of a cloud node.
 *
 * @property supportedSourceTypes The sources in the [CloudNodeInfoSources] multibinding
 */
class FileNodeInfoOpener @Inject constructor(
    private val megaNavigator: MegaNavigator,
    @CloudNodeInfoSources override val supportedSourceTypes: Set<@JvmSuppressWildcards NodeSourceType>,
) : NodeInfoOpener {

    override fun open(node: TypedNode, provider: SingleNodeActionProvider) {
        if (provider.navigationHandler != null) {
            provider.navigationHandler.navigate(FileInfoNavKey(nodeHandle = node.id.longValue))
        } else {
            megaNavigator.openFileInfoActivity(
                context = provider.context,
                handle = node.id.longValue
            )
        }
    }
}
