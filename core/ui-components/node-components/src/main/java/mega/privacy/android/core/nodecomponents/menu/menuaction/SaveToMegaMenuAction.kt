package mega.privacy.android.core.nodecomponents.menu.menuaction

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as SharedResR
import javax.inject.Inject

/**
 * Save to MEGA (import) menu action, used in public link screens
 */
open class SaveToMegaMenuAction @Inject constructor() : DeferrableMenuAction {

    @Composable
    override fun getDescription() = stringResource(id = SharedResR.string.node_option_save_to_mega)

    @Composable
    override fun getIconPainter() = rememberVectorPainter(IconPack.Medium.Thin.Outline.CloudUpload)

    override val orderInCategory = 141

    override val testTag: String = "menu_action:save_to_mega"
}