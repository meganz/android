package mega.privacy.mobile.home.presentation.recents.bucket

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.shared.nodes.selection.rememberNodeSelection
import mega.privacy.mobile.home.presentation.recents.bucket.model.RecentsBucketUiState

class RecentsBucketScreenContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun OfflineEmpty() {
        AndroidThemeForPreviews {
            val uiState = RecentsBucketUiState(
                isLoading = false,
                isOfflineMode = true,
                nodeSourceType = NodeSourceType.CLOUD_DRIVE,
                isSharedSource = false,
            )
            RecentsBucketScreenContent(
                uiState = uiState,
                listState = rememberLazyListState(),
                selection = rememberNodeSelection(items = uiState.items),
                onItemClicked = {},
                onMenuClick = {},
                onLongClick = {},
                contentPadding = PaddingValues(),
            )
        }
    }
}
