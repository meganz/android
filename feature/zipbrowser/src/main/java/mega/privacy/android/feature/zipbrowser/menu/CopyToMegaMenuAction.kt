package mega.privacy.android.feature.zipbrowser.menu

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import mega.privacy.android.core.nodecomponents.menu.menuaction.SaveToMegaMenuAction
import mega.privacy.android.shared.resources.R as SharedResR
import javax.inject.Inject

/**
 * [SaveToMegaMenuAction] as the zip browser labels it. A file inside a zip is not in the account
 * yet, so it is copied there rather than saved; being a [SaveToMegaMenuAction] keeps it on the
 * same click handling.
 */
class CopyToMegaMenuAction @Inject constructor() : SaveToMegaMenuAction() {

    @Composable
    override fun getDescription() =
        stringResource(id = SharedResR.string.zip_browser_action_copy_to_mega)

    override val testTag: String = "menu_action:copy_to_mega"
}
