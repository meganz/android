package mega.privacy.android.feature.sync.ui.synclist.folders

import android.net.Uri
import mega.privacy.android.feature.sync.ui.model.SyncUiItem

internal sealed interface SyncFoldersAction {

    data class CardExpanded(val syncUiItem: SyncUiItem, val expanded: Boolean) : SyncFoldersAction

    data class PauseRunClicked(val syncUiItem: SyncUiItem) : SyncFoldersAction

    data class LocalFolderSelected(val syncUiItem: SyncUiItem, val uri: Uri) : SyncFoldersAction
}
