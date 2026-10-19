package mega.privacy.android.core.nodecomponents.menu.provider

import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.model.NodeSelectionMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType

/**
 * Provider for a source that shows no node menu options.
 *
 * A module contributes this provider so that "no menu" is a deliberate choice for the source,
 * because [mega.privacy.android.core.nodecomponents.menu.registry.NodeMenuProviderRegistry] throws
 * for a source without a provider.
 *
 * @property supportedSourceType The source that shows no node menu options
 */
class EmptyNodeMenuOptionsProvider(
    override val supportedSourceType: NodeSourceType,
) : NodeMenuOptionsProvider {

    override fun getBottomSheetOptions(): Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>> =
        emptySet()

    override fun getSelectionModeOptions(): Set<@JvmSuppressWildcards NodeSelectionMenuItem<MenuActionWithIcon>> =
        emptySet()
}
