package mega.privacy.android.domain.usecase.node

import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.TypedFileNode
import javax.inject.Inject

/**
 * Gets the [FileTypeInfo] of a file node from its name, or from its content when the name does
 * not give the type.
 *
 * A file name without a known extension gives [UnMappedFileTypeInfo]. In this case the type comes
 * from [GetFileTypeInfoByContentUseCase], so that a file without an extension opens in the
 * correct viewer. This use case exists so that each screen that opens a file node uses the same
 * check.
 */
class ResolveFileTypeInfoUseCase @Inject constructor(
    private val getFileTypeInfoByContentUseCase: GetFileTypeInfoByContentUseCase,
) {
    /**
     * @return the type from the name of [node]. When that type is [UnMappedFileTypeInfo], the
     * type from the content of [node], or the [UnMappedFileTypeInfo] when the content does not
     * give a type.
     */
    suspend operator fun invoke(node: TypedFileNode): FileTypeInfo {
        val type = node.type
        if (type !is UnMappedFileTypeInfo) return type
        return getFileTypeInfoByContentUseCase(node) ?: type
    }
}
