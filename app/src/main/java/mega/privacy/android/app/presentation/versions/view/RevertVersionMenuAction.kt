package mega.privacy.android.app.presentation.versions.view

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.app.R
import mega.privacy.android.icon.pack.IconPack

/**
 * Menu action that reverts a previous version of a file, so that it becomes the current version
 */
data object RevertVersionMenuAction : MenuActionWithIcon {

    @Composable
    override fun getDescription() = stringResource(id = R.string.general_revert)

    @Composable
    override fun getIconPainter() = rememberVectorPainter(IconPack.Medium.Thin.Outline.ClockRotate)

    override val orderInCategory = 145

    override val testTag: String = "menu_action:revert_version"
}
