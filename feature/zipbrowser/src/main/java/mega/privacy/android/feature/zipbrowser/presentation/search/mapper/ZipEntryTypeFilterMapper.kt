package mega.privacy.android.feature.zipbrowser.presentation.search.mapper

import mega.privacy.android.domain.entity.AudioFileTypeInfo
import mega.privacy.android.domain.entity.ImageFileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.TypedFileNode
import mega.privacy.android.domain.entity.node.TypedFolderNode
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.shared.nodes.mapper.FileTypeCategory
import javax.inject.Inject

/**
 * Maps an archive entry to the Cloud Drive type filter category it belongs to.
 *
 * Cloud Drive gets the category from the SDK, which knows only the nodes in the account, so this
 * mapper finds the category from the file type and the extension of the entry. The extensions are
 * grouped by [FileTypeCategory], which is close to the SDK lists but not the same, so a few
 * extensions get a different category than in Cloud Drive.
 */
internal class ZipEntryTypeFilterMapper @Inject constructor() {

    operator fun invoke(node: TypedNode): TypeFilterOption = when (node) {
        is TypedFolderNode -> TypeFilterOption.Folder
        is TypedFileNode -> when (node.type) {
            is ImageFileTypeInfo -> TypeFilterOption.Images
            is VideoFileTypeInfo -> TypeFilterOption.Video
            is AudioFileTypeInfo -> TypeFilterOption.Audio
            is PdfFileTypeInfo -> TypeFilterOption.Pdf
            else -> byExtension(node.type.extension.ifEmpty { node.name.substringAfterLast('.', "") })
        }

        else -> TypeFilterOption.Other
    }

    private fun byExtension(extension: String): TypeFilterOption {
        // OpenOffice formats share one icon category, but each belongs to a different filter.
        when (extension.lowercase()) {
            "odt" -> return TypeFilterOption.Documents
            "odp" -> return TypeFilterOption.Presentation
            "ods", "csv" -> return TypeFilterOption.Spreadsheet
        }
        return when (FileTypeCategory.fromExtension(extension)) {
            FileTypeCategory.Text,
            FileTypeCategory.Word,
            FileTypeCategory.Pages,
                -> TypeFilterOption.Documents

            FileTypeCategory.PowerPoint,
            FileTypeCategory.Keynote,
                -> TypeFilterOption.Presentation

            FileTypeCategory.Excel,
            FileTypeCategory.Spreadsheet,
            FileTypeCategory.Numbers,
                -> TypeFilterOption.Spreadsheet

            FileTypeCategory.Image, FileTypeCategory.Raw -> TypeFilterOption.Images
            FileTypeCategory.Video -> TypeFilterOption.Video
            FileTypeCategory.Audio -> TypeFilterOption.Audio
            FileTypeCategory.Pdf -> TypeFilterOption.Pdf
            else -> TypeFilterOption.Other
        }
    }
}
