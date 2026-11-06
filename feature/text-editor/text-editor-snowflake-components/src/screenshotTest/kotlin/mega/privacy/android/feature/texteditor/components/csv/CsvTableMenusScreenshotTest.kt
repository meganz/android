package mega.privacy.android.feature.texteditor.components.csv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.android.core.ui.tokens.theme.DSTokens

/**
 * Screenshot test for the column and row menus in Edit mode. The live menu is a popup, which the screenshot engine cannot
 * capture, so the rows are rendered in the same container the popup gives them.
 */
class CsvTableMenusScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun ColumnMenu() {
        MenuContainer {
            CsvColumnMenuContent(editable = true, canRename = true, canDelete = true, onAction = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun RowMenu() {
        MenuContainer {
            CsvRowMenuContent(editable = true, canDelete = false, onAction = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun CornerMenu() {
        MenuContainer {
            CsvCornerMenuContent(firstRowIsHeader = true, enabled = true, onToggleHeaderRow = {})
        }
    }

    @Composable
    private fun MenuContainer(content: @Composable () -> Unit) {
        AndroidThemeForPreviews {
            Surface(
                shape = DSTokens.shapes.medium,
                color = DSTokens.colors.background.surface1,
                modifier = Modifier.padding(8.dp),
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) { content() }
            }
        }
    }
}
