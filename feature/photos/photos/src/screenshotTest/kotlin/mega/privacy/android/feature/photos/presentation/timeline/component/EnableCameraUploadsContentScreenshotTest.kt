package mega.privacy.android.feature.photos.presentation.timeline.component

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

class EnableCameraUploadsContentScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun EnableCameraUploadsContentDefault() {
        AndroidThemeForPreviews {
            EnableCameraUploadsContent(
                onEnable = {},
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
