package mega.privacy.android.feature.zipbrowser.presentation.search

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.search.DateFilterOption
import mega.privacy.android.domain.entity.search.TypeFilterOption
import mega.privacy.android.feature.zipbrowser.presentation.search.model.ZipSearchUiState
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.model.NodeSubtitleText
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode

/**
 * The search reuses the shared search shell, so these goldens pin what the archive search
 * decides: the Type and Last modified chips, the chip label for a selected option, and the folder
 * at the start of each result subtitle. The search field fades in from zero alpha, so the goldens
 * do not show the query or the placeholder.
 */
class ZipSearchContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipSearchContentNoFilter() {
        AndroidThemeForPreviews {
            Content(
                ZipSearchUiState(
                    scopeName = ARCHIVE_NAME,
                    archiveName = ARCHIVE_NAME,
                    query = "report",
                    isPreSearch = false,
                    results = listOf(
                        folder(1L, "reports", location = ARCHIVE_NAME, folders = 0, files = 4),
                        file(2L, "report.txt", ARCHIVE_NAME, TextFileTypeInfo("text/plain", "txt")),
                        file(3L, "report_2025.docx", "documents/2025", UnMappedFileTypeInfo("docx")),
                        file(4L, "report_summary.pdf", "documents", PdfFileTypeInfo),
                    ),
                )
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipSearchContentTypeDocumentsWithLocation() {
        AndroidThemeForPreviews {
            Content(
                ZipSearchUiState(
                    scopeName = ARCHIVE_NAME,
                    archiveName = ARCHIVE_NAME,
                    isPreSearch = false,
                    typeFilter = TypeFilterOption.Documents,
                    results = listOf(
                        file(2L, "notes.txt", ARCHIVE_NAME, TextFileTypeInfo("text/plain", "txt")),
                        file(3L, "report_2025.docx", "documents/2025", UnMappedFileTypeInfo("docx")),
                        file(5L, "minutes.odt", "documents/meetings", UnMappedFileTypeInfo("odt")),
                    ),
                )
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipSearchContentDateFilterNoResults() {
        AndroidThemeForPreviews {
            Content(
                ZipSearchUiState(
                    scopeName = ARCHIVE_NAME,
                    archiveName = ARCHIVE_NAME,
                    isPreSearch = false,
                    dateModifiedFilter = DateFilterOption.Last7Days,
                )
            )
        }
    }

    @Composable
    private fun Content(uiState: ZipSearchUiState) {
        ZipSearchContent(
            uiState = uiState,
            onQueryChanged = {},
            onBack = {},
            filterOptionsProvider = { null },
            onFilterOptionSelected = { _, _ -> },
            onRetry = {},
            onOpenFolder = {},
            onOpenImage = {},
            onOpenEntry = {},
            onEntryMenuClicked = {},
        )
    }
}

private val iconMapper = FileTypeIconMapper()

private fun folder(id: Long, name: String, location: String, folders: Int, files: Int) =
    ZipEntryTypedFolderNode(
        entryPath = name,
        archivePath = ARCHIVE_PATH,
        id = NodeId(id),
        name = name,
        childFolderCount = folders,
        childFileCount = files,
    ).let { node ->
        NodeViewItem<TypedNode>(
            node = node,
            title = LocalizedText.Literal(node.name),
            subtitle = NodeSubtitleText.WithLocation(
                location = location,
                subtitle = NodeSubtitleText.FolderSubtitle(folders, files),
            ),
            iconRes = node.getIcon(iconMapper),
            isFolderNode = true,
        )
    }

private fun file(id: Long, name: String, location: String, type: FileTypeInfo) =
    ZipEntryTypedFileNode(
        entryPath = "$location/$name",
        archivePath = ARCHIVE_PATH,
        isNestedArchive = false,
        id = NodeId(id),
        name = name,
        size = 24_576L,
        modificationTime = MODIFIED,
        type = type,
    ).let { node ->
        NodeViewItem<TypedNode>(
            node = node,
            title = LocalizedText.Literal(node.name),
            subtitle = NodeSubtitleText.WithLocation(
                location = location,
                subtitle = NodeSubtitleText.FileSubtitle(
                    fileSizeValue = node.size,
                    modificationTime = MODIFIED,
                    showPublicLinkCreationTime = false,
                ),
            ),
            iconRes = node.getIcon(iconMapper),
        )
    }

private const val ARCHIVE_NAME = "archive.zip"
private const val ARCHIVE_PATH = "/storage/emulated/0/Download/archive.zip"
private const val MODIFIED = 1_759_000_000L
