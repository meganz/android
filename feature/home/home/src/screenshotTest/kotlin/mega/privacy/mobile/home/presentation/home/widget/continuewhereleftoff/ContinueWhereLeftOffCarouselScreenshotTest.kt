package mega.privacy.mobile.home.presentation.home.widget.continuewhereleftoff

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.domain.entity.continuewhereleftoff.ContinueWhereLeftOffItem
import mega.privacy.android.domain.entity.continuewhereleftoff.RecentlyUsedType

/**
 * Screenshot tests for the Continue where you left off Home widget: the empty state with the
 * shared header, and the carousel with the header chevron.
 */
class ContinueWhereLeftOffCarouselScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContinueWhereLeftOffEmpty() {
        AndroidThemeForPreviews {
            ContinueWhereLeftOffCarousel(
                items = emptyList(),
                isLoading = false,
                onItemClick = {},
                onViewAllClick = {},
            )
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ContinueWhereLeftOffItems() {
        AndroidThemeForPreviews {
            ContinueWhereLeftOffCarousel(
                items = (1L..3L).map { handle ->
                    ContinueWhereLeftOffItem(
                        nodeHandle = handle,
                        title = "Document $handle.pdf",
                        type = RecentlyUsedType.PDF,
                        lastAccessedTimestamp = 1712880000L + handle,
                    )
                },
                isLoading = false,
                onItemClick = {},
                onViewAllClick = {},
            )
        }
    }
}
