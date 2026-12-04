package mega.privacy.android.domain.usecase.offline

import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.offline.OfflineFileInformation
import mega.privacy.android.domain.repository.FileSystemRepository
import javax.inject.Inject

/**
 * Get the title, artist and album tags of an offline audio file from the local file at
 * [OfflineFileInformation.absolutePath].
 */
class GetOfflineAudioMetadataUseCase @Inject constructor(
    private val fileSystemRepository: FileSystemRepository,
) {

    /**
     * Invoke
     *
     * @param offlineFileInformation The offline file
     * @return The tags, or null when the file is not an audio file
     */
    suspend operator fun invoke(offlineFileInformation: OfflineFileInformation): AudioMetadata? {
        if (offlineFileInformation.fileTypeInfo !is AudioFileTypeInfo) return null

        return fileSystemRepository.getAudioMetadata(offlineFileInformation.absolutePath)
    }
}
