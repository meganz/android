package mega.privacy.android.core.nodecomponents.action

import mega.privacy.android.domain.entity.node.FileNodeContent
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException

/**
 * Result of [NodeActionHandlerViewModel.prepareRemoteZip]
 */
sealed interface RemoteZipPreparation {

    /**
     * The zip browser can read the cloud zip file without a download
     *
     * @property content the prepared zip file to open
     */
    data class Ready(val content: FileNodeContent.RemoteZipFile) : RemoteZipPreparation

    /**
     * The file must download before it opens
     */
    data object Download : RemoteZipPreparation

    /**
     * The zip file cannot open, and a download cannot open it either
     *
     * @property cause the reason that the zip file cannot open
     */
    data class Failed(val cause: ZipArchiveException) : RemoteZipPreparation
}
