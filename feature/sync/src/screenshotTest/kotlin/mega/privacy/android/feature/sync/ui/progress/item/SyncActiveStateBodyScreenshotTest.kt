package mega.privacy.android.feature.sync.ui.progress.item

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews
import mega.privacy.android.feature.sync.domain.entity.progress.SyncEngineWork
import mega.privacy.android.feature.sync.ui.model.progress.SyncProgressBody
import mega.privacy.android.feature.sync.ui.preview.CombinedThemeLargeFontPreviews
import mega.privacy.android.feature.sync.ui.preview.CombinedThemePhoneLandscapePreviews

class SyncActiveStateBodyScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveBodyPreparing() {
        AndroidThemeForPreviews { Body(SyncProgressBody.Preparing(1_309)) }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveBodyNoActiveTransfers() {
        AndroidThemeForPreviews { Body(SyncProgressBody.UpToDate(isAccountFull = false)) }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun SyncActiveBodyChecking() {
        AndroidThemeForPreviews { Body(SyncProgressBody.Busy(SyncEngineWork.Scanning)) }
    }

    @PreviewTest
    @CombinedThemeLargeFontPreviews
    @Composable
    fun SyncActiveBodyPreparingLargeFont() {
        AndroidThemeForPreviews { Body(SyncProgressBody.Preparing(1_309)) }
    }

    @PreviewTest
    @CombinedThemePhoneLandscapePreviews
    @Composable
    fun SyncActiveBodyNoActiveTransfersLandscape() {
        AndroidThemeForPreviews { Body(SyncProgressBody.UpToDate(isAccountFull = false)) }
    }

    @Composable
    private fun Body(body: SyncProgressBody) {
        SyncActiveStateBody(body = body, modifier = Modifier.fillMaxSize())
    }
}
