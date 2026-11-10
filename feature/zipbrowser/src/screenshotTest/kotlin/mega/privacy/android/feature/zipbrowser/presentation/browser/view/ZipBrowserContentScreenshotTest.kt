package mega.privacy.android.feature.zipbrowser.presentation.browser.view

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.components.indicators.LargeHUD
import mega.android.core.ui.model.LocalizedText
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateContentDescriptionScreenshot
import mega.privacy.android.core.test.weblate.WeblateSnackbarScreenshot
import mega.privacy.android.shared.resources.R as sharedR
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFolderNode
import mega.privacy.android.domain.entity.PdfFileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.TextFileTypeInfo
import mega.privacy.android.domain.entity.VideoFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.node.SortDirection
import mega.privacy.android.domain.entity.node.TypedNode
import mega.privacy.android.domain.entity.preference.ViewType
import mega.privacy.android.feature.zipbrowser.model.ZipBrowserListState
import mega.privacy.android.shared.nodes.extension.getIcon
import mega.privacy.android.shared.nodes.mapper.FileTypeIconMapper
import mega.privacy.android.shared.nodes.model.NodeSortConfiguration
import mega.privacy.android.shared.nodes.model.NodeSortOption
import mega.privacy.android.shared.nodes.model.NodeSubtitleText
import mega.privacy.android.shared.nodes.model.NodeViewItem
import mega.privacy.android.shared.nodes.model.TypedNodeItem
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.android.shared.nodes.selection.rememberNodeSelectionState
import kotlin.time.Duration.Companion.seconds

/**
 * The listing borrows the Cloud Drive components, so what these goldens pin is the part this
 * feature decides: which entries the archive contributes, the count header above them, and how the
 * folder reads in each view type and in selection mode.
 */
class ZipBrowserContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentList() {
        AndroidThemeForPreviews {
            Content(viewType = ViewType.LIST)
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentGrid() {
        AndroidThemeForPreviews {
            Content(viewType = ViewType.GRID)
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentSelection() {
        AndroidThemeForPreviews {
            Content(viewType = ViewType.LIST, selectedIds = setOf(NodeId(1L), NodeId(3L)))
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentEmptyFolder() {
        AndroidThemeForPreviews {
            Content(viewType = ViewType.LIST, items = emptyList())
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentError() {
        AndroidThemeForPreviews {
            ZipBrowserContent(
                listState = ZipBrowserListState.Error(
                    title = "archive.zip",
                    cause = mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException.Corrupted(),
                ),
                selection = rememberNodeSelection<TypedNode>(items = emptyList()),
                onAction = {},
                onOpenFolder = {},
                onOpenFile = {},
                onEntryMenuClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentDownloadedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = pluralStringResource(
                    sharedR.plurals.zip_browser_downloaded_items,
                    2,
                    2,
                    "Holiday 2026",
                ),
            ) {
                Content(viewType = ViewType.LIST)
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentNotExtractedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = pluralStringResource(
                    sharedR.plurals.zip_browser_items_not_extracted,
                    2,
                    2,
                ),
            ) {
                Content(viewType = ViewType.LIST)
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentStoppedOfflineSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(sharedR.string.zip_browser_extract_stopped_offline),
            ) {
                Content(viewType = ViewType.LIST)
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentEntryFailedSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(sharedR.string.zip_browser_error_entry_failed_title),
            ) {
                Content(viewType = ViewType.LIST)
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentUnreadableNameSnackbar() {
        AndroidThemeForPreviews {
            WeblateSnackbarScreenshot(
                snackbarText = stringResource(sharedR.string.zip_browser_error_unreadable_name),
            ) {
                Content(viewType = ViewType.LIST)
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserContentOpeningEntry() {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(sharedR.string.zip_browser_opening_entry, "Report.pdf"),
                tooltipAlignment = Alignment.Center,
                tooltipOffset = DpOffset(x = 0.dp, y = 56.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Content(viewType = ViewType.LIST)
                    LargeHUD(modifier = Modifier.align(Alignment.Center))
                }
            }
        }
    }

    @Composable
    private fun Content(
        viewType: ViewType,
        items: List<TypedNodeItem<TypedNode>> = sampleItems,
        selectedIds: Set<NodeId> = emptySet(),
    ) {
        ZipBrowserContent(
            listState = ZipBrowserListState.Data(
                title = "02_video",
                archivePath = "/storage/emulated/0/Download/archive.zip",
                currentEntryPath = "02_video",
                items = items,
                currentViewType = viewType,
                sortConfiguration = NodeSortConfiguration(
                    NodeSortOption.Name,
                    SortDirection.Ascending,
                ),
                isEncrypted = false,
            ),
            selection = rememberNodeSelection(
                items = items,
                state = rememberNodeSelectionState(initialSelectedIds = selectedIds),
            ),
            onAction = {},
            onOpenFolder = {},
            onOpenFile = {},
            onEntryMenuClicked = {},
        )
    }
}

private val iconMapper = FileTypeIconMapper()

private fun folder(id: Long, name: String, folders: Int, files: Int) =
    ZipEntryTypedFolderNode(
        entryPath = name,
        archivePath = ARCHIVE,
        id = NodeId(id),
        name = name,
        childFolderCount = folders,
        childFileCount = files,
    ).let { node ->
        NodeViewItem<TypedNode>(
            node = node,
            title = LocalizedText.Literal(node.name),
            subtitle = NodeSubtitleText.FolderSubtitle(folders, files),
            iconRes = node.getIcon(iconMapper),
            isFolderNode = true,
        )
    }

private fun file(
    id: Long,
    name: String,
    size: Long,
    type: mega.privacy.android.domain.entity.FileTypeInfo,
    duration: String? = null,
) = ZipEntryTypedFileNode(
    entryPath = name,
    archivePath = ARCHIVE,
    isNestedArchive = false,
    id = NodeId(id),
    name = name,
    size = size,
    modificationTime = MODIFIED,
    type = type,
).let { node ->
    NodeViewItem<TypedNode>(
        node = node,
        title = LocalizedText.Literal(node.name),
        subtitle = NodeSubtitleText.FileSubtitle(
            fileSizeValue = size,
            modificationTime = MODIFIED,
            showPublicLinkCreationTime = false,
        ),
        iconRes = node.getIcon(iconMapper),
        isVideoNode = duration != null,
        duration = duration,
    )
}

private const val ARCHIVE = "/storage/emulated/0/Download/archive.zip"
private const val MODIFIED = 1_759_000_000L

private val sampleItems: List<TypedNodeItem<TypedNode>> = listOf(
    folder(1L, "01_images", folders = 1, files = 208),
    folder(2L, "08_deep_nesting", folders = 2, files = 9),
    file(3L, "00_README.txt", 20L, TextFileTypeInfo("text/plain", "txt")),
    file(4L, "01_baseline.jpg", 14_381L, StaticImageFileTypeInfo("image/jpeg", "jpg")),
    file(
        5L,
        "01_clip.mp4",
        14_381L,
        VideoFileTypeInfo("video/mp4", "mp4", 2.seconds),
        duration = "0:02",
    ),
    file(6L, "01_doc.pdf", 2_048L, PdfFileTypeInfo),
)
