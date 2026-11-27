package mega.privacy.android.core.nodecomponents.action.clickhandler

import kotlinx.coroutines.launch
import mega.android.core.ui.model.menu.MenuAction
import mega.privacy.android.core.nodecomponents.action.SingleNodeActionProvider
import mega.privacy.android.core.nodecomponents.menu.menuaction.VersionsMenuAction
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import javax.inject.Inject

/**
 * Opens the versions screen of the node. [ApiFeatures.VersionsFileComposeUI] selects the Compose
 * or the legacy screen. When the flag read fails, the legacy screen opens.
 */
class VersionsActionClickHandler @Inject constructor(
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) : SingleNodeAction {
    override fun canHandle(action: MenuAction): Boolean = action is VersionsMenuAction
    override fun handle(action: MenuAction, node: TypedNode, provider: SingleNodeActionProvider) {
        provider.coroutineScope.launch {
            val isComposeEnabled = runCatching {
                getFeatureFlagValueUseCase(ApiFeatures.VersionsFileComposeUI)
            }.getOrDefault(false)
            val launcher = if (isComposeEnabled) {
                provider.versionsComposeLauncher
            } else {
                provider.versionsLauncher
            }
            launcher.launch(node.id.longValue)
        }
    }
}
