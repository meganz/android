package mega.privacy.android.feature.chat.sharedfiles.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import kotlinx.collections.immutable.persistentListOf
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.chat.sharedfiles.model.SharedFilesUiState
import java.time.ZoneOffset

/**
 * Screenshot tests for the chat shared files screen: the loading, empty, list and selection
 * states, the options sheet of one file and the remove confirmation.
 *
 * The send dates are shown in UTC, so that the goldens do not depend on the time zone of the
 * machine that renders them.
 */
class SharedFilesScreenScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SharedFilesScreenLoading() {
        SharedFilesContentForTest(uiState = SharedFilesUiState.Loading)
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SharedFilesScreenEmpty() {
        SharedFilesContentForTest(
            uiState = SharedFilesPreviewData.data(items = persistentListOf()),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SharedFilesScreenList() {
        SharedFilesContentForTest(uiState = SharedFilesPreviewData.data())
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SharedFilesScreenLoadingMore() {
        SharedFilesContentForTest(
            uiState = SharedFilesPreviewData.data(hasMore = true, isLoadingMore = true),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SharedFilesScreenSelection() {
        SharedFilesContentForTest(
            uiState = SharedFilesPreviewData.data(),
            selectedIds = setOf(1L, 2L),
        )
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SharedFileOptionsSheet() {
        AndroidThemeForPreviews {
            SharedFileOptionsSheetContent(
                message = SharedFilesPreviewData.messages.first(),
                availableActions = SharedFilesPreviewData.allActions,
                canRemove = true,
                onImport = {},
                onDownload = {},
                onAvailableOfflineChange = {},
                onForward = {},
                onRemove = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SharedFileOptionsSheetRestricted() {
        AndroidThemeForPreviews {
            SharedFileOptionsSheetContent(
                message = SharedFilesPreviewData.messages[1],
                availableActions = SharedFilesPreviewData.allActions.copy(
                    canSaveOffline = false,
                    canImport = false,
                    canForward = false,
                ),
                canRemove = false,
                onImport = {},
                onDownload = {},
                onAvailableOfflineChange = {},
                onForward = {},
                onRemove = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RemoveSharedFilesDialogSeveral() {
        AndroidThemeForPreviews {
            RemoveSharedFilesDialog(
                count = 2,
                onConfirm = {},
                onDismiss = {},
            )
        }
    }

    @Composable
    private fun SharedFilesContentForTest(
        uiState: SharedFilesUiState,
        selectedIds: Set<Long> = emptySet(),
    ) {
        AndroidThemeForPreviews {
            SharedFilesContent(
                uiState = uiState,
                selectedIds = selectedIds,
                onSelectionChange = {},
                onBackClick = {},
                onLoadMore = {},
                onFileClick = {},
                onMoreClick = {},
                onSelectionAction = {},
                zoneId = ZoneOffset.UTC,
            )
        }
    }
}
