package mega.privacy.android.feature.zipbrowser.presentation.browser.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.zipbrowser.ZipArchiveException

/**
 * Each [ZipArchiveException] cause selects a different title, description and action, so each cause
 * has its own golden. The previous browser showed one "format not supported" message for all of
 * them.
 */
class ZipBrowserStateViewsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserEmpty() {
        AndroidThemeForPreviews {
            ZipBrowserEmptyView()
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserErrorCorrupted() {
        AndroidThemeForPreviews {
            ZipBrowserErrorView(
                cause = ZipArchiveException.Corrupted(),
                archiveName = ARCHIVE_NAME,
                onRetry = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserErrorRemoteReadFailed() {
        AndroidThemeForPreviews {
            ZipBrowserErrorView(
                cause = ZipArchiveException.RemoteReadFailed(),
                archiveName = ARCHIVE_NAME,
                onRetry = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserErrorUnsupportedFormat() {
        AndroidThemeForPreviews {
            ZipBrowserErrorView(
                cause = ZipArchiveException.UnsupportedFormat(extension = "rar"),
                archiveName = ARCHIVE_NAME,
                onRetry = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipBrowserErrorInsufficientStorage() {
        AndroidThemeForPreviews {
            ZipBrowserErrorView(
                cause = ZipArchiveException.InsufficientStorage(
                    requiredBytes = 2_000_000_000L,
                    availableBytes = 100_000_000L,
                ),
                archiveName = ARCHIVE_NAME,
                onRetry = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipNotEnoughSpace() {
        AndroidThemeForPreviews {
            ZipNotEnoughSpaceDialog(
                fileName = "Queenstown.mov",
                bytesToFree = 1_200_000_000L,
                onDismiss = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipEntryCountHeaderMany() {
        AndroidThemeForPreviews {
            ZipEntryCountHeader(count = 318)
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ZipEntryCountHeaderOne() {
        AndroidThemeForPreviews {
            ZipEntryCountHeader(count = 1)
        }
    }

    private companion object {
        const val ARCHIVE_NAME = "Holiday 2026.zip"
    }
}
