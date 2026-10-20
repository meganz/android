package mega.privacy.android.data.mapper.node

import mega.privacy.android.domain.entity.node.FolderChildInfo
import nz.mega.sdk.MegaApiJava
import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaFolderChildInfo
import javax.inject.Inject

/**
 * Maps the SDK's folder child counts to [FolderChildInfo].
 */
class FolderChildInfoMapper @Inject constructor() {

    /**
     * Invoke
     *
     * @param info the SDK counts, null when the SDK could not answer
     * @param hasMediaCounts true when the query asked for the per mime type counts
     * @return the counts, or null when the SDK reported an error, so that a failed query is not
     * read as an empty folder
     */
    operator fun invoke(info: MegaFolderChildInfo?, hasMediaCounts: Boolean): FolderChildInfo? {
        if (info == null || info.error != MegaError.API_OK) return null
        return FolderChildInfo(
            total = info.totalNum,
            files = info.numFiles,
            folders = info.numFolders,
            mediaFiles = if (hasMediaCounts) {
                info.getNumByMimeType(MegaApiJava.FILE_TYPE_ALL_VISUAL_MEDIA).coerceAtLeast(0)
            } else {
                null
            },
        )
    }
}
