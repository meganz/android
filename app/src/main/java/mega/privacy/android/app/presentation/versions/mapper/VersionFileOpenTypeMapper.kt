package mega.privacy.android.app.presentation.versions.mapper

import mega.privacy.android.app.presentation.versions.model.VersionFileOpenType
import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.UrlFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import javax.inject.Inject

/**
 * Maps the file type of a version to the viewer that opens it, with the rules of the legacy
 * versions screen
 */
class VersionFileOpenTypeMapper @Inject constructor() {

    /**
     * Returns the viewer that opens a version with the given file type and size
     *
     * @param fileTypeInfo The file type of the version
     * @param size The size of the version, in bytes
     * @return The viewer that opens the version
     */
    operator fun invoke(fileTypeInfo: FileTypeInfo, size: Long): VersionFileOpenType =
        when (fileTypeInfo) {
            is ImageFileTypeInfo -> VersionFileOpenType.Image
            is VideoFileTypeInfo, is AudioFileTypeInfo -> VersionFileOpenType.Media
            UrlFileTypeInfo -> VersionFileOpenType.Url
            PdfFileTypeInfo -> VersionFileOpenType.Pdf
            // The legacy screen also opens files of unknown type (application/octet-stream, which
            // includes files without an extension) in the text editor.
            is TextFileTypeInfo, is UnMappedFileTypeInfo ->
                if (size <= TextFileTypeInfo.MAX_SIZE_OPENABLE_TEXT_FILE) {
                    VersionFileOpenType.Text
                } else {
                    VersionFileOpenType.Unsupported
                }

            else -> VersionFileOpenType.Unsupported
        }
}
