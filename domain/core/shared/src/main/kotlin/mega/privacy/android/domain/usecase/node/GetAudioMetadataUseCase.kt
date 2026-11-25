package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.mediaplayer.AudioMetadata
import mega.privacy.android.domain.entity.node.NodeContentUri
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.repository.FileSystemRepository
import javax.inject.Inject

/**
 * Get the title, artist and album tags of an audio node.
 *
 * A local copy is read when one exists. Otherwise the file is read through the streaming server.
 * The server is left running: a player can start using it while the read is still in progress,
 * and the read has no time limit.
 */
class GetAudioMetadataUseCase @Inject constructor(
    private val getNodeContentUriUseCase: GetNodeContentUriUseCase,
    private val fileSystemRepository: FileSystemRepository,
) {

    /**
     * Invoke
     *
     * @param node The file node
     * @return The tags, or null when the node is not an audio file
     */
    suspend operator fun invoke(node: TypedFileNode): AudioMetadata? {
        if (node.type !is AudioFileTypeInfo) return null

        return when (val content = getNodeContentUriUseCase(node)) {
            is NodeContentUri.LocalContentUri ->
                fileSystemRepository.getAudioMetadata(content.file.absolutePath)

            is NodeContentUri.RemoteContentUri ->
                fileSystemRepository.getAudioMetadataFromUrl(content.url)
        }
    }
}
