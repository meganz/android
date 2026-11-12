package mega.privacy.android.feature.sync.domain.entity.megapicker

import mega.privacy.android.domain.entity.node.TypedNode

/**
 * Domain model for a node in the Mega Picker folder list with usage info.
 *
 * @property node The folder or file node
 * @property isDisabled True if the folder is the Camera Uploads, Media Uploads or My chat files
 * folder, or the cloud folder of a sync of this device
 * @property isUsedBySyncOrBackup True if the folder is the cloud folder of a sync of this device.
 * The picker then disables the selection of its parent folders.
 */
internal data class MegaPickerNodeInfo(
    val node: TypedNode,
    val isDisabled: Boolean = false,
    val isUsedBySyncOrBackup: Boolean = false,
)
