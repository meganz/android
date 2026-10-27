package mega.privacy.android.feature.sync.ui.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.core.test.weblate.WeblateContentDescriptionScreenshot
import mega.privacy.android.shared.resources.R as sharedR

class SyncCardProgressPanelScreenshotTest {

    /** The click label is read by TalkBack only, so the tooltip shows it for translators. */
    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardProgressPanelOpenDescription() {
        AndroidThemeForPreviews {
            WeblateContentDescriptionScreenshot(
                description = stringResource(sharedR.string.sync_card_panel_open_description),
                tooltipAlignment = Alignment.TopCenter,
                tooltipOffset = DpOffset(x = 0.dp, y = 76.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SyncCardProgressPanel(
                        panel = SyncCardPanelUi.Progress(
                            fraction = 0.42f,
                            tone = SyncCardBarTone.Success,
                            itemsLeft = 172,
                            speedBytesPerSecond = 4_404_019L,
                        ),
                        onClick = {},
                    )
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncCardProgressPanelVariants() {
        AndroidThemeForPreviews {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                listOf(
                    SyncCardPanelUi.Progress(
                        fraction = 0.42f,
                        tone = SyncCardBarTone.Success,
                        itemsLeft = 172,
                        speedBytesPerSecond = 4_404_019L,
                    ),
                    SyncCardPanelUi.Progress(
                        fraction = 0.42f,
                        tone = SyncCardBarTone.Neutral,
                        itemsLeft = 172,
                        speedBytesPerSecond = null,
                    ),
                    SyncCardPanelUi.Progress(
                        fraction = 0.42f,
                        tone = SyncCardBarTone.Success,
                        itemsLeft = null,
                        speedBytesPerSecond = null,
                    ),
                    SyncCardPanelUi.Checking,
                    SyncCardPanelUi.ReviewIssues,
                    SyncCardPanelUi.Upgrade,
                    SyncCardPanelUi.Progress(
                        fraction = 0.08f,
                        tone = SyncCardBarTone.Neutral,
                        itemsLeft = 12_045,
                        speedBytesPerSecond = null,
                    ),
                ).forEach { panel ->
                    SyncCardProgressPanel(panel = panel, onClick = {})
                }
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SyncCardProgressPanel(
                        panel = SyncCardPanelUi.Progress(
                            fraction = 0.42f,
                            tone = SyncCardBarTone.Success,
                            itemsLeft = 172,
                            speedBytesPerSecond = 4_404_019L,
                        ),
                        onClick = {},
                    )
                }
            }
        }
    }
}
