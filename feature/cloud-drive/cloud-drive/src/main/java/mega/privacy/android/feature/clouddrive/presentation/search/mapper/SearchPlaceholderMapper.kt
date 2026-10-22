package mega.privacy.android.feature.clouddrive.presentation.search.mapper

import mega.android.core.ui.model.LocalizedText
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.policy.NodeSourceUiPolicyRegistry
import mega.privacy.android.shared.resources.R as sharedR
import javax.inject.Inject

/**
 * Mapper to convert search parameters to search placeholder text
 */
class SearchPlaceholderMapper @Inject constructor(
    private val nodeSourceUiPolicyRegistry: NodeSourceUiPolicyRegistry,
) {
    /**
     * Invoke
     *
     * @param nodeSourceType the source type of the search
     * @param nodeName the node name (optional)
     * @return LocalizedText representing the search placeholder
     */
    operator fun invoke(
        nodeSourceType: NodeSourceType,
        nodeName: String?,
    ) = if (!nodeName.isNullOrEmpty()) {
        LocalizedText.StringRes(
            resId = sharedR.string.search_placeholder_folder,
            formatArgs = listOf(nodeName)
        )
    } else {
        LocalizedText.StringRes(
            nodeSourceUiPolicyRegistry[nodeSourceType].searchPlaceholder
                ?: sharedR.string.search_bar_placeholder_text
        )
    }
}
