package mega.privacy.android.feature.myaccount.presentation.editprofile.view

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import mega.android.core.ui.preview.CombinedThemePreviews
import mega.android.core.ui.theme.AndroidThemeForPreviews

/**
 * Screenshots for [LogoutSection], one for each warning that can show below the "Log out" button.
 */
class LogoutSectionScreenshotTest {

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LogoutSectionNoWarning() {
        AndroidThemeForPreviews {
            LogoutSection(offlineFilesExist = false, transfersExist = false, onLogoutClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LogoutSectionOfflineWarning() {
        AndroidThemeForPreviews {
            LogoutSection(offlineFilesExist = true, transfersExist = false, onLogoutClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LogoutSectionTransfersWarning() {
        AndroidThemeForPreviews {
            LogoutSection(offlineFilesExist = false, transfersExist = true, onLogoutClick = {})
        }
    }

    @PreviewTest
    @CombinedThemePreviews
    @Composable
    fun LogoutSectionOfflineAndTransfersWarning() {
        AndroidThemeForPreviews {
            LogoutSection(offlineFilesExist = true, transfersExist = true, onLogoutClick = {})
        }
    }
}
