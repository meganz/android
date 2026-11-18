package mega.privacy.android.app.presentation.versions.view

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Component-level baselines for the Compose components of the file versions list.
 */
class VersionsListComponentsScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VersionListItemStates() {
        AndroidThemeForPreviews {
            Column {
                VersionListItem(
                    item = previewVersionItem(isCurrentVersion = true),
                    isSelected = false,
                    isInSelectionMode = false,
                    onItemClicked = {},
                    onLongClicked = {},
                    onMoreClicked = {},
                )
                VersionListItem(
                    item = previewVersionItem(isCurrentVersion = false),
                    isSelected = true,
                    isInSelectionMode = true,
                    onItemClicked = {},
                    onLongClicked = {},
                    onMoreClicked = {},
                )
                VersionListItem(
                    item = previewVersionItem(isCurrentVersion = false),
                    isSelected = false,
                    isInSelectionMode = true,
                    onItemClicked = {},
                    onLongClicked = {},
                    onMoreClicked = {},
                )
                VersionListItem(
                    item = previewVersionItem(isCurrentVersion = true),
                    isSelected = false,
                    isInSelectionMode = true,
                    onItemClicked = {},
                    onLongClicked = {},
                    onMoreClicked = {},
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VersionSectionHeaders() {
        AndroidThemeForPreviews {
            Column {
                VersionSectionHeader(
                    title = versionSectionTitle(isCurrentVersion = true, previousVersionsCount = 0),
                    size = null,
                )
                VersionSectionHeader(
                    title = versionSectionTitle(isCurrentVersion = false, previousVersionsCount = 3),
                    size = "4.5 MB",
                )
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VersionsTopBarWithActions() {
        AndroidThemeForPreviews {
            VersionsTopBar(
                showDeleteHistory = true,
                showSelect = true,
                onBackPressed = {},
                onDeleteHistoryClicked = {},
                onSelectClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VersionsTopBarWithoutActions() {
        AndroidThemeForPreviews {
            VersionsTopBar(
                showDeleteHistory = false,
                showSelect = false,
                onBackPressed = {},
                onDeleteHistoryClicked = {},
                onSelectClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VersionsSelectionTopBarAllActions() {
        AndroidThemeForPreviews {
            VersionsSelectionTopBar(
                selectedCount = 1,
                showDownload = true,
                showRevert = true,
                showDelete = true,
                showSelectAll = true,
                showClearSelection = true,
                onExitSelectionClicked = {},
                onDownloadClicked = {},
                onRevertClicked = {},
                onDeleteClicked = {},
                onSelectAllClicked = {},
                onClearSelectionClicked = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun VersionsSelectionTopBarRevertOnly() {
        AndroidThemeForPreviews {
            VersionsSelectionTopBar(
                selectedCount = 2,
                showDownload = false,
                showRevert = true,
                showDelete = false,
                showSelectAll = true,
                showClearSelection = true,
                onExitSelectionClicked = {},
                onDownloadClicked = {},
                onRevertClicked = {},
                onDeleteClicked = {},
                onSelectAllClicked = {},
                onClearSelectionClicked = {},
            )
        }
    }
}
