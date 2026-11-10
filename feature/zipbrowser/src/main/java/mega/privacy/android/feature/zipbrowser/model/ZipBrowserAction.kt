package mega.privacy.android.feature.zipbrowser.model

import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration

sealed interface ZipBrowserAction {

    data class ChangeViewType(val viewType: ViewType) : ZipBrowserAction

    data class SortChanged(val configuration: NodeSortConfiguration) : ZipBrowserAction

    data object Retry : ZipBrowserAction
}
