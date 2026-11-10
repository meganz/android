package mega.privacy.android.feature.pdfviewer.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.icon.pack.IconPack
import mega.privacy.android.shared.resources.R as sharedR

/**
 * App bar "Save to MEGA" action for a PDF opened from another app.
 *
 * The PDF viewer does not use `SaveToMegaMenuAction`, because its `orderInCategory` puts the
 * action after Share. The design order is Search, Save to MEGA, Share.
 */
internal data object PdfSaveToMegaAction : MenuActionWithIcon {
    @Composable
    override fun getIconPainter() =
        rememberVectorPainter(IconPack.Medium.Thin.Outline.CloudUpload)

    override val testTag = "pdf_viewer:save_to_mega"

    @Composable
    override fun getDescription() = stringResource(sharedR.string.node_option_save_to_mega)
}
