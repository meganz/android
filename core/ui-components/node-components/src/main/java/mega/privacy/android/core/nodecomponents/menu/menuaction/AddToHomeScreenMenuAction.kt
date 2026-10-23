package mega.privacy.android.core.nodecomponents.menu.menuaction

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as SharedResR
import javax.inject.Inject

class AddToHomeScreenMenuAction @Inject constructor() : MenuActionWithIcon {

    @Composable
    override fun getDescription() =
        stringResource(id = SharedResR.string.node_options_add_to_home_screen)

    @Composable
    override fun getIconPainter() =
        rememberVectorPainter(IconPack.Medium.Thin.Outline.SmartphoneIncoming)

    override val orderInCategory = 152

    override val testTag: String = "menu_action:add_to_home_screen"
}
