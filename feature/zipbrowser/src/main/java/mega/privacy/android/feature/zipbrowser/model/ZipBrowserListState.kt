package mega.privacy.android.feature.zipbrowser.model

import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.TypedNodeItem

/**
 * The listing of one archive folder.
 *
 * @property title the archive name at the root, the folder name below it
 */
internal sealed interface ZipBrowserListState {

    val title: String

    data class Loading(override val title: String) : ZipBrowserListState

    /**
     * @property currentEntryPath the folder being shown, null at the archive root
     * @property items the entries of the current folder, folders first then files
     * @property isEncrypted whether the archive holds encrypted entries; listing still works
     * @property extractAll the archive summary for Extract all, null below the archive root or when
     * the archive has no files
     */
    data class Data(
        override val title: String,
        val archivePath: String,
        val currentEntryPath: String?,
        val items: List<TypedNodeItem<TypedNode>>,
        val currentViewType: ViewType,
        val sortConfiguration: NodeSortConfiguration,
        val isEncrypted: Boolean,
        val extractAll: ZipExtractAllInfo? = null,
    ) : ZipBrowserListState {
        val itemCount: Int get() = items.size
    }

    /**
     * @property archiveName the name of the archive that failed, which is what the user knows it by
     * even when the failure happened inside one of its folders
     */
    data class Error(
        override val title: String,
        val cause: ZipArchiveException,
        val archiveName: String = title,
    ) : ZipBrowserListState
}
