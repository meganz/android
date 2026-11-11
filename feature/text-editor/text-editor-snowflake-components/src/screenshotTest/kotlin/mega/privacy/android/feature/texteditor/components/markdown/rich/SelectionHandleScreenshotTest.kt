package mega.privacy.android.feature.texteditor.components.markdown.rich

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.sharedcomponents.selection.SelectionHandle

/**
 * Guards the pixels of the selection handles that the rich editor draws, because the editor
 * goldens render no selection and so show no handle.
 */
class SelectionHandleScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SelectionHandles() {
        AndroidThemeForPreviews {
            val color = LocalTextSelectionColors.current.handleColor
            Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectionHandle(isStart = true, color = color)
                SelectionHandle(isStart = false, color = color)
            }
        }
    }
}
