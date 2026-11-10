package mega.privacy.android.feature.zipbrowser.presentation.preview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.android.tools.screenshot.PreviewTest
import de.palm.composestateevents.consumed
import de.palm.composestateevents.triggered
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateContentDescriptionScreenshot
import mega.privacy.android.domain.entity.FileTypeInfo
import mega.privacy.android.domain.entity.StaticImageFileTypeInfo
import mega.privacy.android.domain.entity.UnMappedFileTypeInfo
import mega.privacy.android.domain.entity.node.NodeId
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipEntryPreviewUiState
import mega.privacy.android.feature.zipbrowser.presentation.preview.model.ZipPreviewPageState
import mega.privacy.android.shared.nodes.model.ZipEntryTypedFileNode
import mega.privacy.android.shared.resources.R as sharedR

/**
 * A failure that a retry may fix offers Try again on the page, and a damaged entry explains itself
 * in a dialog instead, so each has its own golden. A ready page shows an image in the viewer, and
 * any other type as its name and size, so each of those has its own golden too.
 */
class ZipEntryPreviewContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipEntryPreviewRetryableFailure() {
        AndroidThemeForPreviews {
            PreviewContent(
                currentPage = ZipPreviewPageState.Failed(ZipArchiveException.RemoteReadFailed()),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipEntryPreviewDamaged() {
        AndroidThemeForPreviews {
            PreviewContent(
                currentPage = ZipPreviewPageState.Failed(ZipArchiveException.Corrupted()),
                damagedEntryName = ENTRY_PATHS[CURRENT_INDEX].substringAfterLast('/'),
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipEntryPreviewPreparing() {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(sharedR.string.zip_browser_preparing_preview),
                tooltipAlignment = Alignment.Center,
                tooltipOffset = DpOffset(x = 0.dp, y = 48.dp),
            ) {
                PreviewContent(currentPage = ZipPreviewPageState.Pending)
            }
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipEntryPreviewReadyImage() {
        AndroidThemeForPreviews {
            CompositionLocalProvider(
                LocalAsyncImagePreviewHandler provides AsyncImagePreviewHandler {
                    gradientBitmap().asImage()
                },
            ) {
                PreviewContent(
                    currentPage = ZipPreviewPageState.Ready(
                        localPath = "/cache/zip_browser/Holiday/IMG_0002.jpg",
                        sizeInBytes = 2_400_000L,
                    ),
                    fileType = IMAGE_FILE_TYPE,
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipEntryPreviewReadyPlaceholder() {
        AndroidThemeForPreviews {
            PreviewContent(
                currentPage = ZipPreviewPageState.Ready(
                    localPath = "/cache/zip_browser/Holiday/IMG_0002.jpg",
                    sizeInBytes = 2_400_000L,
                ),
            )
        }
    }

    @Composable
    private fun PreviewContent(
        currentPage: ZipPreviewPageState,
        damagedEntryName: String? = null,
        fileType: FileTypeInfo = FILE_TYPE,
    ) {
        val currentPath = ENTRY_PATHS[CURRENT_INDEX]
        ZipEntryPreviewContent(
            uiState = ZipEntryPreviewUiState(
                entryPaths = ENTRY_PATHS,
                initialPageIndex = CURRENT_INDEX,
                fileTypes = ENTRY_PATHS.associateWith { fileType },
                pages = mapOf(currentPath to currentPage),
                entryNodes = mapOf(currentPath to entryNode(currentPath, fileType)),
                damagedEntryEvent = damagedEntryName?.let { triggered(it) } ?: consumed(),
            ),
            onBack = {},
            onEntryAction = { _, _ -> },
            onPageSettled = {},
            onRetry = {},
            onDecodeFailed = {},
            onDamagedEntryEventConsumed = {},
            onPasswordEntered = {},
            onPasswordPromptDismissed = {},
        )
    }

    private fun gradientBitmap(): Bitmap {
        val width = 600
        val height = 400
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            Canvas(this).drawPaint(
                Paint().apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        width.toFloat(),
                        height.toFloat(),
                        Color.rgb(0x1E, 0x88, 0xE5),
                        Color.rgb(0xF4, 0x51, 0x1E),
                        Shader.TileMode.CLAMP,
                    )
                }
            )
        }
    }

    private fun entryNode(path: String, fileType: FileTypeInfo) = ZipEntryTypedFileNode(
        entryPath = path,
        archivePath = "/storage/emulated/0/Download/Holiday.zip",
        isNestedArchive = false,
        id = NodeId(CURRENT_INDEX.toLong()),
        name = path.substringAfterLast('/'),
        size = 2_400_000L,
        modificationTime = 0L,
        type = fileType,
    )

    private companion object {
        const val CURRENT_INDEX = 1
        val ENTRY_PATHS = (1..17).map { "Holiday/IMG_%04d.jpg".format(it) }
        val FILE_TYPE = UnMappedFileTypeInfo(extension = "jpg")
        val IMAGE_FILE_TYPE = StaticImageFileTypeInfo(mimeType = "image/jpeg", extension = "jpg")
    }
}
