package mega.privacy.android.feature.zipbrowser.menu

import dagger.Lazy
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.menu.menuitem.DownloadBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.model.NodeSelectionMenuItem
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.zipbrowser.ZIP_BROWSER
import javax.inject.Inject

/**
 * Provides the options for an entry inside a local archive. An entry is not a cloud node, so only
 * the actions that get the file out of the archive are offered.
 */
class ZipBrowserMenuOptionsProvider @Inject constructor(
    private val downloadMenuItem: Lazy<DownloadBottomSheetMenuItem>,
    private val copyToMegaMenuItem: Lazy<CopyToMegaBottomSheetMenuItem>,
) : NodeMenuOptionsProvider {
    override val supportedSourceType: NodeSourceType = NodeSourceType.ZIP_BROWSER

    override fun getBottomSheetOptions(): Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>> =
        setOf(downloadMenuItem.get(), copyToMegaMenuItem.get())

    override fun getSelectionModeOptions(): Set<@JvmSuppressWildcards NodeSelectionMenuItem<MenuActionWithIcon>> =
        emptySet()
}
