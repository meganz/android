package mega.privacy.android.domain.usecase.chat.message

import mega.privacy.android.domain.repository.CacheRepository
import java.io.File
import javax.inject.Inject

/**
 * Gets the file in the voice clip cache folder where a voice clip is recorded or downloaded.
 */
class GetVoiceClipCacheFileUseCase @Inject constructor(
    private val cacheRepository: CacheRepository,
) {

    /**
     * Invoke
     *
     * @param fileName The name of the voice clip file.
     * @return The file in the voice clip cache folder, or null when the folder is not available.
     *         The file does not exist until the voice clip is recorded or downloaded.
     */
    operator fun invoke(fileName: String): File? = cacheRepository.getVoiceClipCacheFile(fileName)
}
