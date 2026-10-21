package mega.privacy.android.domain.usecase

import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.repository.StreamingServerRepository
import javax.inject.Inject

/**
 * The use case for get local link by http server
 */
class GetFileUrlByImageNodeUseCase @Inject constructor(
    private val streamingServerRepository: StreamingServerRepository,
) {

    /**
     * Get file url by typedImageNode
     *
     * @param typedFileNode
     * @return local link
     */
    suspend operator fun invoke(typedFileNode: TypedFileNode): String? {
        return streamingServerRepository.getFileStreamingUri(typedFileNode)
    }
}