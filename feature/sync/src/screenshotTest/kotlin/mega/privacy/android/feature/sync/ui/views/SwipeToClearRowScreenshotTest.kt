package mega.privacy.android.feature.sync.ui.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class SwipeToClearRowScreenshotTest {

    /**
     * Only the background is recorded: the swipe offset of [SwipeToClearRow] is private state and a
     * preview composes once, so the row cannot be drawn in the middle of a drag.
     */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SwipeToClearBackgroundStates() {
        AndroidThemeForPreviews {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SwipeToClearBackground(
                    thresholdCrossed = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                )
                SwipeToClearBackground(
                    thresholdCrossed = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                )
            }
        }
    }
}
